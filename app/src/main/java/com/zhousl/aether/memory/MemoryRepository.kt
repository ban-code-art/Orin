package com.zhousl.aether.memory

import androidx.room.useReaderConnection
import androidx.room.useWriterConnection
import java.util.UUID
import kotlin.math.exp
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

enum class MemoryItemType(val storageValue: String, val labelZh: String) {
    Preference("preference", "偏好与习惯"),
    Fact("fact", "个人事实"),
    Workflow("workflow", "工作流与方法"),
    Episodic("episodic", "过往经历");

    companion object {
        fun fromStorage(value: String?): MemoryItemType =
            entries.firstOrNull { it.storageValue.equals(value?.trim(), ignoreCase = true) } ?: Fact
    }
}

enum class ProfileSectionKey(val key: String, val titleZh: String) {
    Identity("identity", "身份与背景"),
    Preferences("preferences", "沟通与输出偏好"),
    Habits("habits", "日常习惯与兴趣"),
    Projects("projects", "近期关注与项目"),
    Constraints("constraints", "雷区与固定要求");

    companion object {
        fun fromKey(key: String?): ProfileSectionKey? =
            entries.firstOrNull { it.key.equals(key?.trim(), ignoreCase = true) }
    }
}

data class ScoredMemory(
    val item: MemoryItemEntity,
    val score: Double,
)

/**
 * Repository owning ALL persistence and SQLite FTS5 indexing for the
 * two-tier seamless memory engine (L1 user profile + L2 contextual memories).
 */
class MemoryRepository(
    private val database: NativeMemoryDatabase,
) {
    private val dao = database.memoryDao()
    private val ftsInitMutex = Mutex()
    @Volatile
    private var ftsInitialized = false

    val profileSections: Flow<List<UserProfileSectionEntity>> = dao.observeProfileSections()
    val activeMemories: Flow<List<MemoryItemEntity>> = dao.observeActiveMemories()

    private suspend fun ensureFts5Ready(): Boolean {
        if (ftsInitialized) return true
        return ftsInitMutex.withLock {
            if (ftsInitialized) return@withLock true
            val ok = runCatching {
                database.useWriterConnection { connection ->
                    connection.usePrepared(
                        """
                        CREATE VIRTUAL TABLE IF NOT EXISTS memory_items_fts USING fts5(
                            memory_id UNINDEXED,
                            title,
                            content,
                            search_tokens,
                            tokenize = 'unicode61'
                        )
                        """.trimIndent(),
                    ) { stmt ->
                        stmt.step()
                    }
                }
                true
            }.getOrDefault(false)
            if (ok) ftsInitialized = true
            ok
        }
    }

    // -------------------------------------------------------------------------
    // L1: User Profile Sections (Always-On Static Persona Context)
    // -------------------------------------------------------------------------

    suspend fun getProfileSections(): List<UserProfileSectionEntity> = dao.getProfileSections()

    suspend fun upsertProfileSection(
        sectionKey: String,
        title: String,
        content: String,
    ): UserProfileSectionEntity? {
        val cleanContent = MemoryPrivacyGuard.sanitizeForPromptInjection(content)
        if (cleanContent.isBlank() || MemoryPrivacyGuard.containsBlockedSecret(content)) return null
        val cleanTitle = MemoryPrivacyGuard.sanitizeForPromptInjection(title).ifBlank {
            ProfileSectionKey.fromKey(sectionKey)?.titleZh ?: sectionKey
        }
        val entity = UserProfileSectionEntity(
            sectionKey = sectionKey.trim().lowercase(),
            title = cleanTitle.take(60),
            content = cleanContent.take(1200),
            updatedAtMillis = System.currentTimeMillis(),
        )
        dao.upsertProfileSection(entity)
        return entity
    }

    suspend fun deleteProfileSection(sectionKey: String) {
        dao.deleteProfileSection(sectionKey)
    }

    // -------------------------------------------------------------------------
    // L2: Long-Term Contextual Memories (SQLite FTS5 + Deduplication)
    // -------------------------------------------------------------------------

    suspend fun getActiveMemories(limit: Int = 200): List<MemoryItemEntity> = dao.getActiveMemories(limit)

    suspend fun upsertMemory(
        id: String? = null,
        type: MemoryItemType,
        title: String,
        content: String,
        importance: Double = 0.7,
        sourceSessionId: String? = null,
    ): MemoryItemEntity? {
        if (MemoryPrivacyGuard.containsBlockedSecret(title) || MemoryPrivacyGuard.containsBlockedSecret(content)) {
            return null
        }
        val cleanTitle = MemoryPrivacyGuard.sanitizeForPromptInjection(title).take(120)
        val cleanContent = MemoryPrivacyGuard.sanitizeForPromptInjection(content).take(1000)
        if (cleanTitle.isBlank() || cleanContent.isBlank()) return null

        val now = System.currentTimeMillis()
        val existing = id?.let { dao.getMemoryById(it) } ?: findNearDuplicate(cleanTitle, cleanContent)
        val resolvedId = existing?.id ?: (id?.takeIf { it.isNotBlank() } ?: "mem-${UUID.randomUUID()}")
        val mergedImportance = if (existing != null) {
            maxOf(existing.importance, importance).coerceIn(0.1, 1.0)
        } else {
            importance.coerceIn(0.1, 1.0)
        }

        val entity = MemoryItemEntity(
            id = resolvedId,
            type = type.storageValue,
            title = cleanTitle,
            content = cleanContent,
            searchTokens = MemoryPrivacyGuard.buildSearchTokens("$cleanTitle $cleanContent"),
            importance = mergedImportance,
            status = "active",
            sourceSessionId = sourceSessionId ?: existing?.sourceSessionId,
            createdAtMillis = existing?.createdAtMillis ?: now,
            updatedAtMillis = now,
            lastAccessedAtMillis = now,
        )
        dao.upsertMemory(entity)
        syncFtsRow(entity)
        return entity
    }

    suspend fun deleteMemoryPermanently(id: String) {
        dao.deleteMemoryById(id)
        deleteFtsRow(id)
    }

    suspend fun clearAllMemoriesAndProfile() {
        dao.clearProfileSections()
        dao.clearAllMemories()
        if (ensureFts5Ready()) {
            runCatching {
                database.useWriterConnection { connection ->
                    connection.usePrepared("DELETE FROM memory_items_fts") { stmt -> stmt.step() }
                }
            }
        }
    }

    /**
     * Fast (<10ms) local SQLite FTS5 BM25 retrieval combined with importance & recency ranking,
     * with automatic token-overlap fallback if FTS5 is unavailable on the host runtime.
     */
    suspend fun searchRelevantMemories(
        query: String,
        limit: Int = 4,
        nowMillis: Long = System.currentTimeMillis(),
    ): List<ScoredMemory> {
        val ftsReady = ensureFts5Ready()
        val ftsQuery = MemoryPrivacyGuard.buildFts5OrQuery(query)
        val scoredIds = LinkedHashMap<String, Double>()

        if (ftsReady && ftsQuery.isNotBlank()) {
            runCatching {
                database.useReaderConnection { connection ->
                    connection.usePrepared(
                        """
                        SELECT memory_id, bm25(memory_items_fts) AS rank
                        FROM memory_items_fts
                        WHERE memory_items_fts MATCH ?
                        ORDER BY rank ASC
                        LIMIT ?
                        """.trimIndent(),
                    ) { stmt ->
                        stmt.bindText(1, ftsQuery)
                        stmt.bindLong(2, (limit * 4).coerceAtLeast(16).toLong())
                        while (stmt.step()) {
                            val memId = stmt.getText(0)
                            val bm25 = stmt.getDouble(1)
                            // SQLite FTS5 bm25() returns negative scores (more negative = stronger match).
                            val relevance = 1.0 / (1.0 + exp(bm25.coerceIn(-12.0, 12.0)))
                            scoredIds[memId] = relevance
                        }
                    }
                }
            }
        }

        val candidates = if (scoredIds.isNotEmpty()) {
            dao.getMemoriesByIds(scoredIds.keys.toList())
        } else {
            val queryTokens = MemoryPrivacyGuard.buildSearchTokens(query)
                .split(' ')
                .filter { it.isNotBlank() }
                .toSet()
            if (queryTokens.isEmpty()) {
                emptyList()
            } else {
                dao.getActiveMemories(limit = 200).mapNotNull { item ->
                    val itemTokens = item.searchTokens.split(' ').filter { it.isNotBlank() }.toSet()
                    val hits = queryTokens.intersect(itemTokens).size
                    if (hits == 0) {
                        null
                    } else {
                        scoredIds[item.id] = hits.toDouble() / queryTokens.size.toDouble()
                        item
                    }
                }
            }
        }

        val ranked = candidates.map { item ->
            val ftsScore = scoredIds[item.id] ?: 0.2
            val ageDays = ((nowMillis - item.updatedAtMillis).coerceAtLeast(0L)) / 86_400_000.0
            val recencyScore = exp(-ageDays / 45.0)
            val combined = ftsScore * 0.62 + item.importance * 0.25 + recencyScore * 0.13
            ScoredMemory(item = item, score = combined)
        }
            .sortedByDescending { it.score }
            .take(limit)

        if (ranked.isNotEmpty()) {
            dao.touchMemories(ranked.map { it.item.id }, nowMillis)
        }
        return ranked
    }

    private suspend fun findNearDuplicate(title: String, content: String): MemoryItemEntity? {
        val candidateTokens = MemoryPrivacyGuard.buildSearchTokens("$title $content")
            .split(' ')
            .filter { it.isNotBlank() }
            .toSet()
        if (candidateTokens.isEmpty()) return null

        val active = dao.getActiveMemories(limit = 150)
        return active.firstOrNull { existing ->
            if (existing.title.equals(title, ignoreCase = true)) return@firstOrNull true
            val existingTokens = existing.searchTokens.split(' ').filter { it.isNotBlank() }.toSet()
            if (existingTokens.isEmpty()) return@firstOrNull false
            val intersection = candidateTokens.intersect(existingTokens).size
            val union = candidateTokens.union(existingTokens).size
            union > 0 && (intersection.toDouble() / union.toDouble()) >= 0.72
        }
    }

    private suspend fun syncFtsRow(entity: MemoryItemEntity) {
        if (!ensureFts5Ready()) return
        runCatching {
            database.useWriterConnection { connection ->
                connection.usePrepared("DELETE FROM memory_items_fts WHERE memory_id = ?") { stmt ->
                    stmt.bindText(1, entity.id)
                    stmt.step()
                }
                connection.usePrepared(
                    "INSERT INTO memory_items_fts(memory_id, title, content, search_tokens) VALUES (?, ?, ?, ?)",
                ) { stmt ->
                    stmt.bindText(1, entity.id)
                    stmt.bindText(2, entity.title)
                    stmt.bindText(3, entity.content)
                    stmt.bindText(4, entity.searchTokens)
                    stmt.step()
                }
            }
        }
    }

    private suspend fun deleteFtsRow(id: String) {
        if (!ensureFts5Ready()) return
        runCatching {
            database.useWriterConnection { connection ->
                connection.usePrepared("DELETE FROM memory_items_fts WHERE memory_id = ?") { stmt ->
                    stmt.bindText(1, id)
                    stmt.step()
                }
            }
        }
    }
}
