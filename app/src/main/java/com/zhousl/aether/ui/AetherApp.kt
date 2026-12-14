package com.zhousl.aether.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.zhousl.aether.aetherRuntime
import com.zhousl.aether.data.availableModelOptions
import com.zhousl.aether.data.resolveDefaultChatModelKey
import com.zhousl.aether.data.writeExportDocument
import com.zhousl.aether.ui.theme.AetherScrim
import com.zhousl.aether.ui.theme.AetherTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun AetherApp(
    viewModel: AetherViewModel,
    onNotificationPermissionRequested: () -> Unit = {},
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        viewModel.toastMessages.collect { message ->
            Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
        }
    }

    var pendingExportSession by remember { mutableStateOf<ChatSession?>(null) }
    var pendingSaveAttachment by remember { mutableStateOf<ChatAttachment?>(null) }
    var pendingSettingsInitialPage by remember { mutableStateOf<String?>(null) }

    val imagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 8),
    ) { uris ->
        if (uris.isNotEmpty()) {
            viewModel.addAttachmentsFromUris(uris, AttachmentKind.Image)
        }
    }

    val filePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments(),
    ) { uris ->
        if (uris.isNotEmpty()) {
            viewModel.addAttachmentsFromUris(uris, AttachmentKind.File)
        }
    }

    val exportSessionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/markdown"),
    ) { uri ->
        val session = pendingExportSession
        pendingExportSession = null
        if (uri != null && session != null) {
            scope.launch(Dispatchers.IO) {
                val markdown = buildString {
                    appendLine("# ${session.title}")
                    appendLine()
                    session.messages.forEach { msg ->
                        val role = if (msg.author == MessageAuthor.User) "User" else "Assistant"
                        appendLine("## $role")
                        appendLine()
                        appendLine(msg.text)
                        appendLine()
                    }
                }
                val saved = writeExportDocument(markdown) { mode ->
                    context.contentResolver.openOutputStream(uri, mode)
                }
                withContext(Dispatchers.Main) {
                    Toast.makeText(
                        context,
                        if (saved) "已导出对话" else "导出失败",
                        Toast.LENGTH_SHORT,
                    ).show()
                }
            }
        }
    }

    val saveAttachmentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("*/*"),
    ) { uri ->
        val attachment = pendingSaveAttachment
        pendingSaveAttachment = null
        if (uri != null && attachment != null) {
            scope.launch(Dispatchers.IO) {
                val ok = runCatching {
                    val input = if (attachment.workspacePath.isNotBlank()) {
                        java.io.File(attachment.workspacePath).inputStream()
                    } else {
                        context.contentResolver.openInputStream(Uri.parse(attachment.uri))
                    }
                    input?.use { src ->
                        context.contentResolver.openOutputStream(uri, "w")?.use { dst ->
                            src.copyTo(dst)
                        }
                    }
                    true
                }.getOrDefault(false)
                withContext(Dispatchers.Main) {
                    Toast.makeText(
                        context,
                        if (ok) "已保存附件" else "保存失败",
                        Toast.LENGTH_SHORT,
                    ).show()
                }
            }
        }
    }

    AetherTheme(
        themeMode = uiState.settings.themeMode,
        language = uiState.settings.language,
    ) {
        if (!uiState.isStartupRouteResolved) {
            Box(modifier = Modifier.fillMaxSize())
            return@AetherTheme
        }

        val browserController = remember(context) { context.aetherRuntime.browserController }

        Box(modifier = Modifier.fillMaxSize()) {
        AnimatedContent(
            targetState = uiState.currentScreen,
            transitionSpec = { fadeIn(tween(200)) togetherWith fadeOut(tween(150)) },
            label = "RootScreenTransition",
        ) { screen ->
            when (screen) {
                AppScreen.Onboarding -> OnboardingScreen(
                    step = uiState.onboardingStep,
                    replayMode = uiState.isOnboardingReplay,
                    isFetchingModels = uiState.isFetchingModels,
                    onFetchModels = viewModel::fetchModelsForProvider,
                    onSaveProviderAndFinish = viewModel::saveProviderFromOnboarding,
                    onStepChanged = viewModel::updateOnboardingStep,
                    onSkip = viewModel::skipOnboarding,
                    onClose = viewModel::closeOnboardingReplay,
                )

                AppScreen.Settings -> SettingsScreen(
                    settings = uiState.settings,
                    personaPrefs = uiState.personaPrefs,
                    webSearchSettings = uiState.webSearchSettings,
                    mediaGenerationSettings = uiState.mediaGenerationSettings,
                    profileSections = uiState.profileSections,
                    memoryItems = uiState.memoryItems,
                    providerConfigs = uiState.providerConfigs,
                    isFetchingModels = uiState.isFetchingModels,
                    initialPageName = pendingSettingsInitialPage,
                    onFetchModels = viewModel::fetchModelsForProvider,
                    onSaveProvider = viewModel::saveProviderConfig,
                    onDeleteProvider = viewModel::deleteProviderConfig,
                    onSetProviderEnabled = viewModel::setProviderEnabled,
                    onUpdateDefaultModels = viewModel::updateDefaultModels,
                    onUpdateSystemPrompt = viewModel::updateSystemPrompt,
                    onUpdatePersonaPrefs = viewModel::updatePersonaPreferences,
                    onUpdateWebSearchSettings = viewModel::updateWebSearchSettings,
                    onUpdateMediaGenerationSettings = viewModel::updateMediaGenerationSettings,
                    onSaveProfileSection = viewModel::saveProfileSection,
                    onDeleteProfileSection = viewModel::deleteProfileSection,
                    onSaveMemoryItem = viewModel::saveMemoryItem,
                    onDeleteMemoryItem = viewModel::deleteMemoryItem,
                    onClearAllMemories = viewModel::clearAllMemories,
                    onUpdateLanguage = viewModel::updateLanguage,
                    onUpdateThemeMode = viewModel::updateThemeMode,
                    onUpdateBackgroundExecution = { keep, notify ->
                        if (notify) onNotificationPermissionRequested()
                        viewModel.updateBackgroundExecution(keep, notify)
                    },
                    onReplayOnboarding = viewModel::openOnboardingFromSettings,
                    onBack = {
                        pendingSettingsInitialPage = null
                        viewModel.closeSettings()
                    },
                )

                AppScreen.Chat -> {
                    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
                    val activeSession = remember(uiState.sessions, uiState.currentSessionId) {
                        uiState.sessions.firstOrNull { it.id == uiState.currentSessionId }
                    }
                    val modelOptions = remember(uiState.providerConfigs) {
                        uiState.providerConfigs.availableModelOptions()
                    }
                    val defaultModelKey = remember(uiState.settings, uiState.providerConfigs) {
                        resolveDefaultChatModelKey(uiState.settings, uiState.providerConfigs)
                    }
                    val selectedModelKey = activeSession?.selectedModelKey?.ifBlank { null }
                        ?: uiState.draftSelectedModelKey.ifBlank { null }
                        ?: defaultModelKey

                    ModalNavigationDrawer(
                        drawerState = drawerState,
                        scrimColor = AetherScrim,
                        drawerContent = {
                            ConversationDrawer(
                                sessions = uiState.sessions,
                                selectedSessionId = uiState.currentSessionId,
                                sessionExecutionStates = uiState.sessionExecutionStates,
                                unviewedCompletedSessionIds = uiState.unviewedCompletedSessionIds,
                                userDisplayName = uiState.personaPrefs.userNickname,
                                onNewChat = {
                                    viewModel.startNewChat()
                                    scope.launch { drawerState.close() }
                                },
                                onOpenImageShortcut = {
                                    viewModel.startNewChat()
                                    viewModel.updateDraftInput("帮我画一张：")
                                    scope.launch { drawerState.close() }
                                },
                                onOpenBrowser = {
                                    scope.launch { drawerState.close() }
                                    browserController.openManually()
                                },
                                onOpenCustomize = {
                                    scope.launch { drawerState.close() }
                                    pendingSettingsInitialPage = "Personalization"
                                    viewModel.openSettings()
                                },
                                onSessionSelected = { sessionId ->
                                    viewModel.selectSession(sessionId)
                                    scope.launch { drawerState.close() }
                                },
                                onRenameSession = viewModel::renameSession,
                                onExportSession = { session ->
                                    pendingExportSession = session
                                    exportSessionLauncher.launch("${session.title.take(40)}.md")
                                },
                                onDeleteSession = viewModel::deleteSession,
                                onSettingsSelected = {
                                    scope.launch { drawerState.close() }
                                    pendingSettingsInitialPage = null
                                    viewModel.openSettings()
                                },
                            )
                        },
                    ) {
                        val activeExecution = uiState.sessionExecutionStates[uiState.currentSessionId]
                        ConversationScreen(
                            conversationStateKey = uiState.currentSessionId,
                            messages = activeSession?.messages.orEmpty(),
                            pendingToolInvocations = uiState.pendingToolInvocations,
                            pendingToolInvocationStateKey = activeExecution?.activeResponseGroupId.orEmpty(),
                            pendingResponseBlocks = uiState.pendingResponseBlocks,
                            pendingAssistantText = uiState.pendingAssistantText,
                            pendingStatusText = uiState.pendingStatusText,
                            pendingStatusDetail = uiState.pendingStatusDetail,
                            pendingMediaGeneration = activeExecution?.pendingMediaGeneration,
                            activeTurnStartedAtMillis = activeExecution?.activeTurnStartedAtMillis,
                            pendingInputs = activeExecution?.pendingInputs.orEmpty(),
                            inputValue = uiState.draftInput,
                            draftAttachments = uiState.draftAttachments,
                            modelOptions = modelOptions,
                            modelCatalogInfo = uiState.modelCatalogInfo,
                            selectedModelKey = selectedModelKey,
                            reasoningEffort = uiState.settings.reasoningEffort,
                            thinkingLevelsByProviderModel = uiState.thinkingLevelsByProviderModel,
                            thinkingLevelClampsByProviderModel = uiState.thinkingLevelClampsByProviderModel,
                            isEditing = uiState.editingMessageId != null,
                            showStarterPromptHint = uiState.showStarterPromptHint,
                            onInputChanged = viewModel::updateDraftInput,
                            onModelSelected = viewModel::selectModelForCurrentSession,
                            onModelSelectorOpened = viewModel::refreshModelCatalogs,
                            onReasoningEffortSelected = viewModel::selectReasoningEffort,
                            onRemoveDraftAttachment = viewModel::removeDraftAttachment,
                            onCancelEdit = viewModel::cancelEditingMessage,
                            onSend = viewModel::sendMessage,
                            onMenu = { scope.launch { drawerState.open() } },
                            onNewChat = viewModel::startNewChat,
                            onPickImages = {
                                imagePicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                                )
                            },
                            onPickFiles = {
                                filePicker.launch(arrayOf("*/*"))
                            },
                            onSaveAttachment = { attachment ->
                                pendingSaveAttachment = attachment
                                saveAttachmentLauncher.launch(attachment.name)
                            },
                            onOpenLink = { url -> browserController.openManually(url) },
                            onOpenBrowser = { browserController.openManually() },
                            onEditMessage = viewModel::startEditingMessage,
                            onDeleteMessage = viewModel::deleteMessage,
                            onRedoAgentMessage = viewModel::redoAgentMessage,
                            onRetryUserMessage = viewModel::retryUserMessage,
                            onSwitchUserMessageBranch = viewModel::switchUserMessageBranch,
                            onCopyMessage = { msg -> copyTextToClipboard(context, msg.text) },
                            onPauseGeneration = viewModel::pauseGeneration,
                            onDismissStarterPromptHint = viewModel::dismissStarterPromptHint,
                            webSearchEnabled = uiState.webSearchEnabledForChat,
                            webSearchConfigured = uiState.webSearchSettings.isReady,
                            onToggleWebSearch = viewModel::toggleWebSearchForChat,
                            onOpenSearchSettings = {
                                pendingSettingsInitialPage = "WebSearch"
                                viewModel.openSettings()
                            },
                            onSubmitInteractiveReply = viewModel::sendQuickReply,
                            onRevision = viewModel::selectRevision,
                            revisionVersion = uiState.draftRevision?.version,
                            onClearRevision = viewModel::clearRevision,
                            isSending = uiState.isSending,
                        )
                    }
                }
            }
        }

        NativeBrowserOverlay(
            controller = browserController,
            onAskAiAboutCurrentPage = { pagePrompt ->
                viewModel.sendQuickReply(pagePrompt)
            },
            onOpenExternal = { url -> openExternalUrl(context, url) },
        )
        }
    }
}

private fun copyTextToClipboard(context: Context, text: String) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    clipboard.setPrimaryClip(ClipData.newPlainText("Aether", text))
    Toast.makeText(context, "已复制", Toast.LENGTH_SHORT).show()
}

private fun openExternalUrl(context: Context, rawUrl: String) {
    val normalized = rawUrl.trim()
    if (normalized.isBlank()) return
    val uri = Uri.parse(if (normalized.startsWith("http://") || normalized.startsWith("https://")) normalized else "https://$normalized")
    runCatching {
        context.startActivity(Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }.onFailure {
        Toast.makeText(context, "无法打开链接", Toast.LENGTH_SHORT).show()
    }
}
