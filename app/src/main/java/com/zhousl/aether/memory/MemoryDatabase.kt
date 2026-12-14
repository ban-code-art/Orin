package com.zhousl.aether.memory

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "user_profile_sections")
data class UserProfileSectionEntity(
    @PrimaryKey
    val sectionKey: String,
    val title: String,
    val content: String,
    val updatedAtMillis: Long,
)

@Entity(
    tableName = "memory_items",
    indices = [
        Index(value = ["status", "importance"]),
        Index(value = ["type", "status"]),
        Index(value = ["updatedAtMillis"]),
    ],
)
data class MemoryItemEntity(
    @PrimaryKey
    val id: String,
    val type: String, // preference | fact | episodic | workflow
    val title: String,
    val content: String,
    val searchTokens: String,
    val importance: Double,
    val status: String, // active | archived
    val sourceSessionId: String?,
    val createdAtMillis: Long,
    val updatedAtMillis: Long,
    val lastAccessedAtMillis: Long,
)

@Dao
interface MemoryDao {
    @Query("SELECT * FROM user_profile_sections ORDER BY sectionKey ASC")
    fun observeProfileSections(): Flow<List<UserProfileSectionEntity>>

    @Query("SELECT * FROM user_profile_sections ORDER BY sectionKey ASC")
    suspend fun getProfileSections(): List<UserProfileSectionEntity>

    @Query("SELECT * FROM user_profile_sections WHERE sectionKey = :key LIMIT 1")
    suspend fun getProfileSection(key: String): UserProfileSectionEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProfileSection(section: UserProfileSectionEntity)

    @Query("DELETE FROM user_profile_sections WHERE sectionKey = :key")
    suspend fun deleteProfileSection(key: String)

    @Query("DELETE FROM user_profile_sections")
    suspend fun clearProfileSections()

    @Query("SELECT * FROM memory_items WHERE status = 'active' ORDER BY updatedAtMillis DESC")
    fun observeActiveMemories(): Flow<List<MemoryItemEntity>>

    @Query("SELECT * FROM memory_items WHERE status = 'active' ORDER BY importance DESC, updatedAtMillis DESC LIMIT :limit")
    suspend fun getActiveMemories(limit: Int = 200): List<MemoryItemEntity>

    @Query("SELECT * FROM memory_items WHERE id IN (:ids) AND status = 'active'")
    suspend fun getMemoriesByIds(ids: List<String>): List<MemoryItemEntity>

    @Query("SELECT * FROM memory_items WHERE id = :id LIMIT 1")
    suspend fun getMemoryById(id: String): MemoryItemEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMemory(item: MemoryItemEntity)

    @Query("UPDATE memory_items SET lastAccessedAtMillis = :timestamp WHERE id IN (:ids)")
    suspend fun touchMemories(ids: List<String>, timestamp: Long)

    @Query("DELETE FROM memory_items WHERE id = :id")
    suspend fun deleteMemoryById(id: String)

    @Query("DELETE FROM memory_items")
    suspend fun clearAllMemories()
}

@Database(
    entities = [
        UserProfileSectionEntity::class,
        MemoryItemEntity::class,
    ],
    version = 1,
    exportSchema = false,
)
abstract class NativeMemoryDatabase : RoomDatabase() {
    abstract fun memoryDao(): MemoryDao

    companion object {
        @Volatile
        private var instance: NativeMemoryDatabase? = null

        fun getInstance(context: Context): NativeMemoryDatabase = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(
                context.applicationContext,
                NativeMemoryDatabase::class.java,
                "aether_native_memory.db",
            )
                .setDriver(BundledSQLiteDriver())
                .build()
                .also { instance = it }
        }
    }
}
