package com.zhousl.aether.ui

import android.app.Application
import android.net.Uri
import android.provider.OpenableColumns
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.zhousl.aether.AetherLocaleManager
import com.zhousl.aether.aetherRuntime
import com.zhousl.aether.data.prepareRevision
import com.zhousl.aether.data.thinkingCatalogKey
import com.zhousl.aether.document.RevisionDecision
import com.zhousl.aether.data.AppLanguage
import com.zhousl.aether.data.AppSettings
import com.zhousl.aether.data.AppThemeMode
import com.zhousl.aether.data.CurrentOnboardingVersion
import com.zhousl.aether.data.LlmProviderConfig
import com.zhousl.aether.data.ModelCatalogClient
import com.zhousl.aether.data.PersistedChatWriteIntent
import com.zhousl.aether.data.PersonaAndMemoryPreferences
import com.zhousl.aether.data.ProviderModelCatalogClient
import com.zhousl.aether.data.SessionTurnOutcome
import com.zhousl.aether.data.SessionTurnRequest
import com.zhousl.aether.data.availableModelOptions
import com.zhousl.aether.data.normalizeReasoningEffort
import com.zhousl.aether.data.resolveDefaultChatModelKey
import com.zhousl.aether.data.resolveModelSettings
import com.zhousl.aether.data.withExplicitDefaultChatModel
import com.zhousl.aether.data.withModelOption
import com.zhousl.aether.media.MediaGenerationSettings
import com.zhousl.aether.memory.MemoryItemType
import com.zhousl.aether.web.WebSearchSettings
import java.io.File
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class AetherViewModel(application: Application) : AndroidViewModel(application) {
    private val runtime = application.aetherRuntime
    private val settingsRepository = runtime.settingsRepository
    private val personaPreferencesRepository = runtime.personaPreferencesRepository
    private val webSearchPreferencesRepository = runtime.webSearchPreferencesRepository
    private val mediaGenerationPreferencesRepository = runtime.mediaGenerationPreferencesRepository
    private val memoryRepository = runtime.memoryRepository
    private val chatRepository = runtime.chatRepository
    private val chatStateStore = runtime.chatStateStore
    private val orchestrator = runtime.sessionExecutionManager

    private val _uiState = MutableStateFlow(AetherUiState())
    val uiState: StateFlow<AetherUiState> = _uiState.asStateFlow()

    private val _toastMessages = MutableSharedFlow<String>(extraBufferCapacity = 16)
    val toastMessages = _toastMessages.asSharedFlow()

    init {
        viewModelScope.launch {
            settingsRepository.migrateLegacyProvidersToPi()
            loadCachedCatalogs()
        }

        viewModelScope.launch {
            combine(
                settingsRepository.settings,
                settingsRepository.providerConfigs,
                chatStateStore.state,
                orchestrator.executionStates,
            ) { settings, providers, chatState, executionStates ->
                Quad(settings, providers, chatState, executionStates)
            }.collect { (settings, providers, chatState, executionStates) ->
                val needsOnboarding = settings.onboardingCompletedVersion < CurrentOnboardingVersion &&
                    providers.none { it.isEnabled && it.apiKey.isNotBlank() }

                _uiState.update { current ->
                    val resolvedScreen = if (!current.isStartupRouteResolved) {
                        if (needsOnboarding) AppScreen.Onboarding else AppScreen.Chat
                    } else {
                        current.currentScreen
                    }
                    val activeSessionId = chatState.currentSessionId.ifBlank { DraftSessionId }
                    val activeExecution = executionStates[activeSessionId]
                    current.copy(
                        currentScreen = resolvedScreen,
                        isStartupRouteResolved = true,
                        settings = settings,
                        providerConfigs = providers,
                        sessions = chatState.sessions,
                        currentSessionId = activeSessionId,
                        draftRevision = current.draftRevision?.takeIf { it.sessionId == activeSessionId },
                        sessionExecutionStates = executionStates,
                        isSending = activeExecution?.isRunning == true,
                        pendingResponseSessionId = activeExecution?.takeIf { it.isRunning }?.sessionId,
                        pendingToolInvocations = activeExecution?.pendingToolInvocations.orEmpty(),
                        pendingResponseBlocks = activeExecution?.pendingResponseBlocks.orEmpty(),
                        pendingAssistantText = activeExecution?.pendingAssistantText.orEmpty(),
                        pendingStatusText = activeExecution?.pendingStatusText.orEmpty(),
                        pendingStatusDetail = activeExecution?.pendingStatusDetail.orEmpty(),
                    )
                }
            }
        }

        viewModelScope.launch {
            val snapshots = runCatching { chatRepository.getUsageStatisticsSnapshot() }.getOrDefault(emptyList())
            _uiState.update { it.copy(usageStatisticsSnapshots = snapshots) }
        }

        viewModelScope.launch {
            orchestrator.events.collect { event ->
                if (event.outcome == SessionTurnOutcome.Failure && event.message.isNotBlank()) {
                    _toastMessages.tryEmit(event.message)
                }
                if (event.memoryUpdatedSummary.isNotBlank()) {
                    _toastMessages.tryEmit(event.memoryUpdatedSummary)
                }
                if (event.outcome == SessionTurnOutcome.Success && event.sessionId != _uiState.value.currentSessionId) {
                    _uiState.update { state ->
                        state.copy(unviewedCompletedSessionIds = state.unviewedCompletedSessionIds + event.sessionId)
                    }
                }
            }
        }

        viewModelScope.launch {
            personaPreferencesRepository.preferences.collect { prefs ->
                _uiState.update { it.copy(personaPrefs = prefs) }
            }
        }

        viewModelScope.launch {
            memoryRepository.profileSections.collect { sections ->
                _uiState.update { it.copy(profileSections = sections) }
            }
        }

        viewModelScope.launch {
            memoryRepository.activeMemories.collect { items ->
                _uiState.update { it.copy(memoryItems = items) }
            }
        }

        viewModelScope.launch {
            var initializedDefault = false
            webSearchPreferencesRepository.settings.collect { webSettings ->
                _uiState.update { state ->
                    val nextEnabled = if (!initializedDefault) {
                        initializedDefault = true
                        webSettings.enabledByDefault
                    } else {
                        state.webSearchEnabledForChat
                    }
                    state.copy(
                        webSearchSettings = webSettings,
                        webSearchEnabledForChat = nextEnabled,
                    )
                }
            }
        }

        viewModelScope.launch {
            mediaGenerationPreferencesRepository.settings.collect { mediaSettings ->
                _uiState.update { it.copy(mediaGenerationSettings = mediaSettings) }
            }
        }
    }

    private suspend fun loadCachedCatalogs() {
        val modelInfo = runCatching { settingsRepository.loadModelCatalogCache() }.getOrDefault(emptyMap())
        val thinkingLevels = runCatching { settingsRepository.loadThinkingCatalogCache() }.getOrDefault(emptyMap())
        val thinkingClamps = runCatching { settingsRepository.loadThinkingLevelMapsCache() }.getOrDefault(emptyMap())
        val reasoningModels = runCatching { settingsRepository.loadReasoningModelsCache() }.getOrDefault(emptySet())
        val limits = runCatching { settingsRepository.loadModelLimitsCache() }.getOrDefault(emptyMap())
        _uiState.update {
            it.copy(
                modelCatalogInfo = modelInfo,
                thinkingLevelsByProviderModel = thinkingLevels,
                thinkingLevelClampsByProviderModel = thinkingClamps,
                reasoningModels = reasoningModels,
                modelLimitsByProviderModel = limits,
            )
        }
    }

    // -------------------------------------------------------------------------
    // Navigation & Onboarding
    // -------------------------------------------------------------------------

    fun openSettings() {
        _uiState.update { it.copy(currentScreen = AppScreen.Settings) }
    }

    fun closeSettings() {
        _uiState.update { it.copy(currentScreen = AppScreen.Chat) }
    }

    fun openOnboardingFromSettings() {
        _uiState.update {
            it.copy(
                currentScreen = AppScreen.Onboarding,
                onboardingStep = OnboardingStep.Landing,
                isOnboardingReplay = true,
                onboardingReturnScreen = AppScreen.Settings,
            )
        }
    }

    fun updateOnboardingStep(step: OnboardingStep) {
        _uiState.update { it.copy(onboardingStep = step) }
    }

    fun skipOnboarding() {
        viewModelScope.launch {
            settingsRepository.updateOnboardingSeenVersion(CurrentOnboardingVersion)
            settingsRepository.updateOnboardingCompletedVersion(CurrentOnboardingVersion)
            _uiState.update {
                it.copy(
                    currentScreen = AppScreen.Chat,
                    isOnboardingReplay = false,
                )
            }
        }
    }

    fun closeOnboardingReplay() {
        _uiState.update {
            it.copy(
                currentScreen = it.onboardingReturnScreen,
                isOnboardingReplay = false,
            )
        }
    }

    fun saveProviderFromOnboarding(config: LlmProviderConfig) {
        viewModelScope.launch {
            settingsRepository.upsertProviderConfig(config)
            val updatedSettings = _uiState.value.settings
                .withExplicitDefaultChatModel(config)
                .copy(
                    onboardingSeenVersion = CurrentOnboardingVersion,
                    onboardingCompletedVersion = CurrentOnboardingVersion,
                )
            settingsRepository.updateSettings(updatedSettings)
            settingsRepository.updateOnboardingSeenVersion(CurrentOnboardingVersion)
            settingsRepository.updateOnboardingCompletedVersion(CurrentOnboardingVersion)
            _uiState.update {
                it.copy(
                    currentScreen = AppScreen.Chat,
                    isOnboardingReplay = false,
                    showStarterPromptHint = true,
                )
            }
            refreshModelCatalogs()
        }
    }

    fun dismissStarterPromptHint() {
        _uiState.update { it.copy(showStarterPromptHint = false) }
    }

    // -------------------------------------------------------------------------
    // Sessions & Chat Messaging
    // -------------------------------------------------------------------------

    private var selectionGeneration = 0L

    fun startNewChat() {
        selectionGeneration++
        clearRevision()
        chatStateStore.update(PersistedChatWriteIntent.SyncSnapshot) { persisted ->
            persisted.copy(currentSessionId = DraftSessionId)
        }
        _uiState.update {
            it.copy(
                currentSessionId = DraftSessionId,
                draftInput = "",
                draftAttachments = emptyList(),
                editingSessionId = null,
                editingMessageId = null,
            )
        }
    }

    fun selectSession(sessionId: String) {
        val generation = ++selectionGeneration
        val existing = chatStateStore.state.value.sessions.firstOrNull { it.id == sessionId } ?: return
        if (existing.messageCount > existing.messages.size || existing.messages.any { it.summaryOnly }) {
            viewModelScope.launch {
                val restored = runCatching {
                    chatStateStore.flush()
                    chatRepository.getSessionWithMessages(sessionId)
                }.getOrNull()
                if (generation != selectionGeneration) return@launch
                if (restored == null || restored.messages.size < existing.messageCount ||
                    restored.messages.any { it.summaryOnly }) {
                    _toastMessages.tryEmit("无法读取完整会话，请重试")
                    return@launch
                }
                chatStateStore.update(PersistedChatWriteIntent.SyncSnapshot) { current ->
                    current.copy(sessions = current.sessions.map { if (it === existing) restored else it })
                }
                if (chatStateStore.state.value.sessions.any { it === restored }) activateSession(sessionId)
            }
        } else activateSession(sessionId)
    }

    private fun activateSession(sessionId: String) {
        clearRevision()
        chatStateStore.update(PersistedChatWriteIntent.SyncSnapshot) { persisted ->
            persisted.copy(currentSessionId = sessionId)
        }
        _uiState.update {
            it.copy(
                currentSessionId = sessionId,
                unviewedCompletedSessionIds = it.unviewedCompletedSessionIds - sessionId,
                editingSessionId = null,
                editingMessageId = null,
            )
        }
    }

    fun deleteSession(sessionId: String) {
        selectionGeneration++
        orchestrator.cancelTurn(sessionId)
        chatStateStore.update(PersistedChatWriteIntent.DeleteSession) { persisted ->
            val remaining = persisted.sessions.filterNot { it.id == sessionId }
            val nextCurrent = if (persisted.currentSessionId == sessionId) {
                remaining.firstOrNull()?.id ?: DraftSessionId
            } else {
                persisted.currentSessionId
            }
            persisted.copy(sessions = remaining, currentSessionId = nextCurrent)
        }
    }

    fun renameSession(sessionId: String, newTitle: String) {
        val trimmed = newTitle.trim()
        if (trimmed.isBlank()) return
        chatStateStore.update(PersistedChatWriteIntent.SyncSnapshot) { persisted ->
            persisted.copy(
                sessions = persisted.sessions.map { session ->
                    if (session.id == sessionId) {
                        session.copy(title = trimmed, hasCustomTitle = true)
                    } else {
                        session
                    }
                },
            )
        }
    }

    fun updateDraftInput(value: String) {
        _uiState.update { it.copy(draftInput = value) }
    }

    fun addAttachmentsFromUris(uris: List<Uri>, kind: AttachmentKind) {
        if (uris.isEmpty()) return
        viewModelScope.launch(Dispatchers.IO) {
            val app = getApplication<Application>()
            val attachmentsDir = File(app.filesDir, "attachments").apply { mkdirs() }
            val created = uris.mapNotNull { uri ->
                runCatching {
                    val contentResolver = app.contentResolver
                    var name = "file_${System.currentTimeMillis()}"
                    var sizeBytes: Long? = null
                    contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                        if (cursor.moveToFirst()) {
                            val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                            if (nameIdx >= 0) name = cursor.getString(nameIdx)?.takeIf { it.isNotBlank() } ?: name
                            val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                            if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) sizeBytes = cursor.getLong(sizeIdx)
                        }
                    }
                    val mimeType = contentResolver.getType(uri)
                        ?: if (kind == AttachmentKind.Image) "image/jpeg" else "application/octet-stream"
                    val id = UUID.randomUUID().toString()
                    val safeName = name.replace(Regex("[^A-Za-z0-9._-]"), "_")
                    val localFile = File(attachmentsDir, "${id}_$safeName")
                    contentResolver.openInputStream(uri)?.use { input ->
                        localFile.outputStream().use { output -> input.copyTo(output) }
                    }
                    ChatAttachment(
                        id = id,
                        uri = uri.toString(),
                        name = name,
                        mimeType = mimeType,
                        sizeBytes = sizeBytes ?: localFile.length(),
                        kind = kind,
                        workspacePath = localFile.absolutePath,
                        workspaceState = AttachmentWorkspaceState.Ready,
                    )
                }.getOrNull()
            }
            if (created.isNotEmpty()) {
                _uiState.update { it.copy(draftAttachments = it.draftAttachments + created) }
            }
        }
    }

    fun removeDraftAttachment(attachmentId: String) {
        _uiState.update { state ->
            state.copy(draftAttachments = state.draftAttachments.filterNot { it.id == attachmentId })
        }
    }

    fun selectModelForCurrentSession(modelKey: String, onDone: (Boolean) -> Unit = {}) {
        val state = _uiState.value
        val option = state.providerConfigs.availableModelOptions().firstOrNull { it.key == modelKey }
        if (option == null) {
            onDone(false)
            return
        }
        if (state.currentSessionId == DraftSessionId) {
            _uiState.update { it.copy(draftSelectedModelKey = modelKey) }
        } else {
            chatStateStore.update(PersistedChatWriteIntent.SyncSnapshot) { persisted ->
                persisted.copy(
                    sessions = persisted.sessions.map { s ->
                        if (s.id == state.currentSessionId) s.copy(selectedModelKey = modelKey) else s
                    },
                )
            }
        }
        viewModelScope.launch {
            settingsRepository.updateSettings(state.settings.withModelOption(option))
            onDone(true)
        }
    }

    fun selectReasoningEffort(effort: String) {
        val normalized = normalizeReasoningEffort(effort)
        viewModelScope.launch {
            settingsRepository.updateSettings(_uiState.value.settings.copy(reasoningEffort = normalized))
        }
    }

    fun clearRevision() {
        _uiState.update { it.copy(draftRevision = null) }
    }

    fun selectRevision(messageId: String, card: RichWidget.DocumentArtifact) {
        val state = _uiState.value
        val session = state.sessions.firstOrNull { it.id == state.currentSessionId } ?: return
        val selected = state.withRevision(messageId, card)
        val prefix = state.editingMessageId?.let { id -> session.messages.indexOfFirst { it.id == id } }
            ?: session.messages.size
        if (resolveDocumentRevision(session.id, session.messages, selected.draftRevision!!, prefix)
            !is RevisionDecision.Ready) {
            _toastMessages.tryEmit("原稿不可用或版本冲突，请重新选择")
            return
        }
        _uiState.update { it.copy(draftRevision = selected.draftRevision) }
    }

    private fun requiresReload(session: ChatSession?): Boolean {
        if (session == null || (session.messageCount <= session.messages.size && session.messages.none { it.summaryOnly })) {
            return false
        }
        _toastMessages.tryEmit("会话尚未完整加载，请重新打开")
        return true
    }

    private fun prepareTurn(session: ChatSession, state: AetherUiState): SessionTurnRequest? {
        val last = session.messages.lastOrNull() ?: return null
        val key = session.selectedModelKey.ifBlank { state.draftSelectedModelKey }
            .ifBlank { resolveDefaultChatModelKey(state.settings, state.providerConfigs) }
        val option = state.providerConfigs.availableModelOptions().singleOrNull { it.key == key }
        if (option == null || option.apiKey.isBlank() || last.revisionRefInvalid || last.summaryOnly ||
            orchestrator.isRunning(session.id)) {
            _toastMessages.tryEmit("请确认模型配置、原稿和会话状态后重试")
            return null
        }
        val limits = state.modelLimitsByProviderModel[thinkingCatalogKey(option.piProviderId, option.modelId)]
        val window = limits?.contextWindow ?: 8192
        val limit = window - minOf(limits?.maxOutputTokens ?: 2048, window / 4)
        val revision = if (last.revisionRef == null) null else try {
            session.prepareRevision(limit)
        } catch (e: IllegalArgumentException) {
            _toastMessages.tryEmit(e.message ?: "请重新选择原稿")
            return null
        }
        return SessionTurnRequest(session.id, state.settings.withModelOption(option), session.messages,
            state.providerConfigs, state.webSearchEnabledForChat, revision)
    }

    fun sendMessage() {
        val state = _uiState.value
        val text = state.draftInput.trim()
        val attachments = state.draftAttachments
        if (text.isBlank() && attachments.isEmpty()) return

        if (state.isSending) return
        val editingMessageId = state.editingMessageId
        val editingSessionId = state.editingSessionId
        if (editingMessageId != null && editingSessionId != null) {
            commitEditedMessage(editingSessionId, editingMessageId, text)
            return
        }

        val defaultChatKey = resolveDefaultChatModelKey(state.settings, state.providerConfigs)
        val activeSession = state.sessions.firstOrNull { it.id == state.currentSessionId }
        if (requiresReload(activeSession)) return
        val preferredModelKey = activeSession?.selectedModelKey?.ifBlank { state.draftSelectedModelKey }
            ?: state.draftSelectedModelKey
        val effectiveSettings = resolveModelSettings(
            baseSettings = state.settings,
            providerConfigs = state.providerConfigs,
            preferredModelKey = preferredModelKey,
            fallbackModelKey = defaultChatKey,
        )
        if (effectiveSettings.apiKey.isBlank()) {
            _toastMessages.tryEmit("Please configure an API Key in Settings first.")
            openSettings()
            return
        }

        val now = System.currentTimeMillis()
        val userMessage = ChatMessage(
            id = "msg-${UUID.randomUUID()}",
            author = MessageAuthor.User,
            text = text,
            createdAtMillis = now,
            attachments = attachments,
            revisionRef = state.draftRevision,
        )
        if (state.draftRevision != null) {
            val session = activeSession ?: return
            submitBranch(session, syncActiveBranches(session.messages + userMessage), state, consumeDraft = true)
            return
        }

        val targetSessionId: String
        val requestMessages: List<ChatMessage>
        if (activeSession == null) {
            targetSessionId = "session-${UUID.randomUUID()}"
            val title = text.ifBlank { attachments.firstOrNull()?.name ?: "New Chat" }
                .lineSequence()
                .firstOrNull { it.isNotBlank() }
                ?.trim()
                ?.take(48)
                ?: "New Chat"
            val newSession = ChatSession(
                id = targetSessionId,
                title = title,
                preview = text.take(120),
                messages = listOf(userMessage),
                messageCount = 1,
                lastMessageAtMillis = now,
                selectedModelKey = preferredModelKey.ifBlank { defaultChatKey },
            )
            requestMessages = newSession.messages
            chatStateStore.update(PersistedChatWriteIntent.SyncSnapshot) { persisted ->
                persisted.copy(
                    sessions = listOf(newSession) + persisted.sessions,
                    currentSessionId = targetSessionId,
                )
            }
        } else {
            targetSessionId = activeSession.id
            requestMessages = syncActiveBranches(activeSession.messages + userMessage)
            chatStateStore.update(PersistedChatWriteIntent.SyncSnapshot) { persisted ->
                persisted.copy(
                    sessions = persisted.sessions.map { session ->
                        if (session.id != targetSessionId) return@map session
                        session.copy(
                            messages = requestMessages,
                            messageCount = requestMessages.size,
                            lastMessageAtMillis = now,
                            preview = text.ifBlank { session.preview }.take(120),
                        )
                    },
                    currentSessionId = targetSessionId,
                )
            }
        }

        _uiState.update {
            it.copy(
                currentSessionId = targetSessionId,
                draftRevision = null,
                draftInput = "",
                draftAttachments = emptyList(),
                showStarterPromptHint = false,
            )
        }

        orchestrator.startTurn(
            SessionTurnRequest(
                sessionId = targetSessionId,
                settings = effectiveSettings,
                requestMessages = requestMessages,
                providerConfigs = state.providerConfigs,
                webSearchEnabled = state.webSearchEnabledForChat,
            ),
        )
    }

    fun pauseGeneration() {
        val sessionId = _uiState.value.currentSessionId
        if (sessionId != DraftSessionId) {
            orchestrator.cancelTurn(sessionId)
        }
    }

    fun startEditingMessage(messageId: String) {
        val session = _uiState.value.sessions.firstOrNull { it.id == _uiState.value.currentSessionId } ?: return
        val msg = session.messages.firstOrNull { it.id == messageId && it.author == MessageAuthor.User } ?: return
        _uiState.update {
            it.copy(
                editingSessionId = session.id,
                editingMessageId = msg.id,
                draftInput = msg.text,
                draftRevision = msg.revisionRef,
            )
        }
    }

    fun cancelEditingMessage() {
        clearRevision()
        _uiState.update {
            it.copy(
                editingSessionId = null,
                editingMessageId = null,
                draftInput = "",
            )
        }
    }

    private fun commitEditedMessage(sessionId: String, messageId: String, newText: String) {
        val state = _uiState.value
        val session = state.sessions.firstOrNull { it.id == sessionId } ?: return
        val index = session.messages.indexOfFirst { it.id == messageId }
        if (index < 0) return

        val original = session.messages[index]
        if ((original.revisionRefInvalid || original.summaryOnly) && state.draftRevision == null) {
            _toastMessages.tryEmit("请重新选择原稿")
            return
        }
        val updatedMessage = original.copy(
            id = "msg-${UUID.randomUUID()}",
            branchGroup = null,
            revisionRef = state.draftRevision,
            revisionRefInvalid = false,
            summaryOnly = false,
            text = newText,
            createdAtMillis = System.currentTimeMillis(),
        )
        val truncated = createEditedMessageBranch(
            messages = session.messages,
            messageId = messageId,
            replacement = updatedMessage,
        ) ?: return
        submitBranch(session, truncated, state, consumeDraft = true)
    }

    private fun submitBranch(
        session: ChatSession,
        messages: List<ChatMessage>,
        state: AetherUiState,
        consumeDraft: Boolean = false,
    ) {
        if (requiresReload(session)) return
        val last = messages.last()
        val candidate = session.copy(
            messages = syncActiveBranches(messages), messageCount = messages.size,
            lastMessageAtMillis = last.createdAtMillis, preview = last.text.take(120),
        )
        val request = prepareTurn(candidate, state) ?: return
        // Defer the swap until the actual payload, model and budget have passed validation.
        orchestrator.startTurn(request) {
            val updated = chatStateStore.update(PersistedChatWriteIntent.SyncSnapshot) { persisted ->
                if (persisted.currentSessionId != session.id) persisted
                else persisted.copy(sessions = persisted.sessions.map { if (it == session) candidate else it })
            }
            val applied = updated.sessions.any { it === candidate }
            if (applied && consumeDraft) {
                _uiState.update { current ->
                    if (current.currentSessionId != session.id || current.draftInput != state.draftInput ||
                        current.draftRevision != state.draftRevision || current.draftAttachments != state.draftAttachments
                    ) current else current.copy(
                        editingSessionId = null, editingMessageId = null, draftInput = "",
                        draftAttachments = emptyList(), draftRevision = null, showStarterPromptHint = false,
                    )
                }
            }
            applied
        }
    }

    fun deleteMessage(messageId: String) {
        val sessionId = _uiState.value.currentSessionId
        chatStateStore.update(PersistedChatWriteIntent.SyncSnapshot) { persisted ->
            persisted.copy(
                sessions = persisted.sessions.map { s ->
                    if (s.id != sessionId) return@map s
                    val remaining = syncActiveBranches(s.messages.filterNot { it.id == messageId })
                    s.copy(messages = remaining, messageCount = remaining.size)
                },
            )
        }
    }

    fun redoAgentMessage(messageId: String) {
        val sessionId = _uiState.value.currentSessionId
        val session = _uiState.value.sessions.firstOrNull { it.id == sessionId } ?: return
        val targetIndex = session.messages.indexOfFirst { it.id == messageId }
        if (targetIndex < 0) return
        val lastUserIndex = session.messages.take(targetIndex + 1).indexOfLast { it.author == MessageAuthor.User }
        if (lastUserIndex < 0) return
        retryUserMessage(session.messages[lastUserIndex].id)
    }

    fun retryUserMessage(messageId: String) {
        val state = _uiState.value
        val session = state.sessions.firstOrNull { it.id == state.currentSessionId } ?: return
        val index = session.messages.indexOfFirst { it.id == messageId }
        val branch = replayBranch(session.messages, index, "msg-${UUID.randomUUID()}") ?: run {
            _toastMessages.tryEmit("请重新选择原稿")
            return
        }
        submitBranch(session, branch, state)
    }

    fun switchUserMessageBranch(messageId: String, delta: Int) {
        val sessionId = _uiState.value.currentSessionId
        if (orchestrator.isRunning(sessionId)) return
        clearRevision()
        chatStateStore.update(PersistedChatWriteIntent.SyncSnapshot) { persisted ->
            persisted.copy(
                sessions = persisted.sessions.map { session ->
                    if (session.id != sessionId) return@map session
                    val nextMessages = switchMessageBranch(session.messages, messageId, delta)
                        ?: return@map session
                    session.copy(messages = nextMessages, messageCount = nextMessages.size)
                },
            )
        }
    }

    fun toggleWebSearchForChat() {
        _uiState.update { it.copy(webSearchEnabledForChat = !it.webSearchEnabledForChat) }
    }

    fun updateWebSearchSettings(transform: (WebSearchSettings) -> WebSearchSettings) {
        viewModelScope.launch {
            webSearchPreferencesRepository.update(transform)
        }
    }

    fun sendQuickReply(replyText: String) {
        if (orchestrator.isRunning(_uiState.value.currentSessionId)) return
        val clean = replyText.trim()
        if (clean.isBlank()) return
        val state = _uiState.value
        val defaultChatKey = resolveDefaultChatModelKey(state.settings, state.providerConfigs)
        val activeSession = state.sessions.firstOrNull { it.id == state.currentSessionId }
        if (requiresReload(activeSession)) return
        val preferredModelKey = activeSession?.selectedModelKey?.ifBlank { state.draftSelectedModelKey }
            ?: state.draftSelectedModelKey
        val effectiveSettings = resolveModelSettings(
            baseSettings = state.settings,
            providerConfigs = state.providerConfigs,
            preferredModelKey = preferredModelKey,
            fallbackModelKey = defaultChatKey,
        )
        if (effectiveSettings.apiKey.isBlank()) {
            _toastMessages.tryEmit("Please configure an API Key in Settings first.")
            openSettings()
            return
        }

        val now = System.currentTimeMillis()
        val userMessage = ChatMessage(
            id = "msg-${UUID.randomUUID()}",
            author = MessageAuthor.User,
            text = clean,
            createdAtMillis = now,
        )
        val targetSessionId: String
        val requestMessages: List<ChatMessage>
        if (activeSession == null) {
            targetSessionId = "session-${UUID.randomUUID()}"
            val title = clean.lineSequence().firstOrNull { it.isNotBlank() }?.trim()?.take(48) ?: "New Chat"
            val newSession = ChatSession(
                id = targetSessionId,
                title = title,
                preview = clean.take(120),
                messages = listOf(userMessage),
                messageCount = 1,
                lastMessageAtMillis = now,
                selectedModelKey = preferredModelKey.ifBlank { defaultChatKey },
            )
            requestMessages = newSession.messages
            chatStateStore.update(PersistedChatWriteIntent.SyncSnapshot) { persisted ->
                persisted.copy(
                    sessions = listOf(newSession) + persisted.sessions,
                    currentSessionId = targetSessionId,
                )
            }
        } else {
            targetSessionId = activeSession.id
            requestMessages = syncActiveBranches(activeSession.messages + userMessage)
            chatStateStore.update(PersistedChatWriteIntent.SyncSnapshot) { persisted ->
                persisted.copy(
                    sessions = persisted.sessions.map { session ->
                        if (session.id != targetSessionId) return@map session
                        session.copy(
                            messages = requestMessages,
                            messageCount = requestMessages.size,
                            lastMessageAtMillis = now,
                            preview = clean.take(120),
                        )
                    },
                    currentSessionId = targetSessionId,
                )
            }
        }

        // Preserve any unrelated draftInput/draftAttachments, while safely clearing edit mode.
        _uiState.update {
            it.copy(
                currentSessionId = targetSessionId,
                editingSessionId = null,
                editingMessageId = null,
                showStarterPromptHint = false,
            )
        }

        orchestrator.startTurn(
            SessionTurnRequest(
                sessionId = targetSessionId,
                settings = effectiveSettings,
                requestMessages = requestMessages,
                providerConfigs = state.providerConfigs,
                webSearchEnabled = state.webSearchEnabledForChat,
            ),
        )
    }

    // -------------------------------------------------------------------------
    // Providers, Models & Settings
    // -------------------------------------------------------------------------

    fun fetchModelsForProvider(
        config: LlmProviderConfig,
        onResult: (List<String>) -> Unit,
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(isFetchingModels = true) }
            try {
                val result = ProviderModelCatalogClient.fetchModels(config)
                if (result.models.isEmpty() && !result.error.isNullOrBlank()) {
                    _toastMessages.tryEmit(result.error)
                }
                onResult(result.models)
            } finally {
                _uiState.update { it.copy(isFetchingModels = false) }
            }
        }
    }

    fun saveProviderConfig(config: LlmProviderConfig) {
        viewModelScope.launch {
            settingsRepository.upsertProviderConfig(config)
            if (_uiState.value.settings.defaultChatModelKey.isBlank()) {
                val next = _uiState.value.settings.withExplicitDefaultChatModel(config)
                settingsRepository.updateSettings(next)
            }
            refreshModelCatalogs()
        }
    }

    fun deleteProviderConfig(id: String) {
        viewModelScope.launch {
            settingsRepository.removeProviderConfig(id)
        }
    }

    fun setProviderEnabled(id: String, enabled: Boolean) {
        viewModelScope.launch {
            settingsRepository.setProviderEnabled(id, enabled)
        }
    }

    fun updateDefaultModels(
        chat: String,
        title: String,
    ) {
        viewModelScope.launch {
            val s = _uiState.value.settings
            settingsRepository.updateDefaultModelKeys(
                chat = chat,
                title = title,
                summarizing = s.defaultSummarizingModelKey,
                naming = s.defaultNamingModelKey,
                compacting = s.defaultCompactingModelKey,
            )
        }
    }

    fun updateSystemPrompt(prompt: String) {
        viewModelScope.launch {
            settingsRepository.updateSystemPrompt(prompt)
        }
    }

    fun updatePersonaPreferences(transform: (PersonaAndMemoryPreferences) -> PersonaAndMemoryPreferences) {
        viewModelScope.launch {
            personaPreferencesRepository.update(transform)
        }
    }

    fun saveProfileSection(sectionKey: String, title: String, content: String) {
        viewModelScope.launch {
            val saved = memoryRepository.upsertProfileSection(sectionKey, title, content)
            if (saved == null && content.isNotBlank()) {
                _toastMessages.tryEmit("内容包含敏感密钥或为空，未写入画像")
            }
        }
    }

    fun deleteProfileSection(sectionKey: String) {
        viewModelScope.launch {
            memoryRepository.deleteProfileSection(sectionKey)
        }
    }

    fun saveMemoryItem(
        id: String? = null,
        type: MemoryItemType,
        title: String,
        content: String,
    ) {
        viewModelScope.launch {
            val saved = memoryRepository.upsertMemory(
                id = id,
                type = type,
                title = title,
                content = content,
            )
            if (saved == null) {
                _toastMessages.tryEmit("包含敏感信息或内容为空，已拦截保存")
            }
        }
    }

    fun deleteMemoryItem(id: String) {
        viewModelScope.launch {
            memoryRepository.deleteMemoryPermanently(id)
        }
    }

    fun clearAllMemories() {
        viewModelScope.launch {
            memoryRepository.clearAllMemoriesAndProfile()
            _toastMessages.tryEmit("已彻底清空全部个人画像与长期记忆")
        }
    }

    fun updateMediaGenerationSettings(transform: (MediaGenerationSettings) -> MediaGenerationSettings) {
        viewModelScope.launch {
            mediaGenerationPreferencesRepository.update(transform)
        }
    }

    fun updateLanguage(language: AppLanguage) {
        viewModelScope.launch {
            settingsRepository.updateLanguage(language)
            AetherLocaleManager.apply(language)
        }
    }

    fun updateThemeMode(themeMode: AppThemeMode) {
        viewModelScope.launch {
            settingsRepository.updateThemeMode(themeMode)
        }
    }

    fun updateBackgroundExecution(keepRunning: Boolean, notifyOnCompletion: Boolean) {
        viewModelScope.launch {
            val updated = _uiState.value.settings.copy(
                keepTasksRunningInBackground = keepRunning,
                notifyOnTaskCompletion = notifyOnCompletion,
            )
            settingsRepository.updateUserSettings(updated)
        }
    }

    fun refreshModelCatalogs() {
        viewModelScope.launch(Dispatchers.IO) {
            val options = _uiState.value.providerConfigs.availableModelOptions()
            if (options.isEmpty()) return@launch
            val thinking = runCatching { ProviderModelCatalogClient.fetchPublicThinkingCatalog(options) }.getOrNull()
            if (thinking != null && thinking.levelsByProviderModel.isNotEmpty()) {
                settingsRepository.saveThinkingCatalogCache(
                    cache = thinking.levelsByProviderModel,
                    levelMaps = thinking.levelMapsByProviderModel,
                    reasoningModels = thinking.reasoningModels,
                    limits = thinking.limitsByProviderModel,
                )
                _uiState.update {
                    it.copy(
                        thinkingLevelsByProviderModel = thinking.levelsByProviderModel,
                        thinkingLevelClampsByProviderModel = thinking.levelMapsByProviderModel,
                        reasoningModels = thinking.reasoningModels,
                        modelLimitsByProviderModel = thinking.limitsByProviderModel,
                    )
                }
            }
            val catalog = runCatching { ModelCatalogClient.fetchModelInfo(options) }.getOrNull()
            if (!catalog.isNullOrEmpty()) {
                settingsRepository.saveModelCatalogCache(catalog)
                _uiState.update { it.copy(modelCatalogInfo = it.modelCatalogInfo + catalog) }
            }
        }
    }

    private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)
}
