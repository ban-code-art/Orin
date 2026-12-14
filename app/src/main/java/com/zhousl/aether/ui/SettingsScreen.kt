package com.zhousl.aether.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zhousl.aether.BuildConfig
import com.zhousl.aether.R
import com.zhousl.aether.data.AppLanguage
import com.zhousl.aether.data.AppSettings
import com.zhousl.aether.data.AppThemeMode
import com.zhousl.aether.data.DisabledAuxiliaryModelKey
import com.zhousl.aether.data.LlmProviderConfig
import com.zhousl.aether.data.PersonaAndMemoryPreferences
import com.zhousl.aether.data.PersonaPreset
import com.zhousl.aether.data.PiProviderCatalog
import com.zhousl.aether.data.ProviderModelOption
import com.zhousl.aether.data.ResponseLengthStyle
import com.zhousl.aether.data.ToneWarmthStyle
import com.zhousl.aether.data.availableModelOptions
import com.zhousl.aether.data.pi.PiProviderAuthState
import com.zhousl.aether.data.resolveDefaultChatModelKey
import com.zhousl.aether.data.resolveDefaultTitleModelKey
import com.zhousl.aether.media.ImageGenProtocol
import com.zhousl.aether.media.MediaGenerationSettings
import com.zhousl.aether.media.MediaProviderPresets
import com.zhousl.aether.media.VideoGenProtocol
import com.zhousl.aether.memory.MemoryItemEntity
import com.zhousl.aether.memory.MemoryItemType
import com.zhousl.aether.memory.ProfileSectionKey
import com.zhousl.aether.memory.UserProfileSectionEntity
import com.zhousl.aether.web.WebSearchProvider
import com.zhousl.aether.web.WebSearchSettings
import com.zhousl.aether.ui.theme.AetherAccent
import com.zhousl.aether.ui.theme.AetherFloatingControl
import com.zhousl.aether.ui.theme.AetherFloatingControlBorder
import com.zhousl.aether.ui.theme.AetherOnPrimary
import com.zhousl.aether.ui.theme.AetherOnSurface
import com.zhousl.aether.ui.theme.AetherOnSurfaceVariant
import com.zhousl.aether.ui.theme.AetherPlaceholder
import com.zhousl.aether.ui.theme.AetherPrimary
import com.zhousl.aether.ui.theme.AetherSettingsBackground
import com.zhousl.aether.ui.theme.AetherShadowColor
import com.zhousl.aether.ui.theme.AetherSurface
import com.zhousl.aether.ui.theme.AetherTextTertiary

private enum class SettingsPage {
    Hub,
    Providers,
    AddProvider,
    EditProvider,
    DefaultModels,
    Personalization,
    MemoryProfile,
    MemoryLibrary,
    WebSearch,
    MediaGeneration,
    General,
    Notifications,
    About,
}

@Composable
fun SettingsScreen(
    settings: AppSettings,
    personaPrefs: PersonaAndMemoryPreferences,
    webSearchSettings: WebSearchSettings,
    mediaGenerationSettings: MediaGenerationSettings,
    profileSections: List<UserProfileSectionEntity>,
    memoryItems: List<MemoryItemEntity>,
    providerConfigs: List<LlmProviderConfig>,
    isFetchingModels: Boolean,
    initialPageName: String? = null,
    onFetchModels: (LlmProviderConfig, (List<String>) -> Unit) -> Unit,
    onSaveProvider: (LlmProviderConfig) -> Unit,
    onDeleteProvider: (String) -> Unit,
    onSetProviderEnabled: (String, Boolean) -> Unit,
    onUpdateDefaultModels: (chat: String, title: String) -> Unit,
    onUpdateSystemPrompt: (String) -> Unit,
    onUpdatePersonaPrefs: ((PersonaAndMemoryPreferences) -> PersonaAndMemoryPreferences) -> Unit,
    onUpdateWebSearchSettings: ((WebSearchSettings) -> WebSearchSettings) -> Unit,
    onUpdateMediaGenerationSettings: ((MediaGenerationSettings) -> MediaGenerationSettings) -> Unit,
    onSaveProfileSection: (sectionKey: String, title: String, content: String) -> Unit,
    onDeleteProfileSection: (sectionKey: String) -> Unit,
    onSaveMemoryItem: (id: String?, type: MemoryItemType, title: String, content: String) -> Unit,
    onDeleteMemoryItem: (String) -> Unit,
    onClearAllMemories: () -> Unit,
    onUpdateLanguage: (AppLanguage) -> Unit,
    onUpdateThemeMode: (AppThemeMode) -> Unit,
    onUpdateBackgroundExecution: (keepRunning: Boolean, notifyOnCompletion: Boolean) -> Unit,
    onReplayOnboarding: () -> Unit,
    onBack: () -> Unit,
) {
    val resolvedInitialPage = remember(initialPageName) {
        initialPageName?.let { name -> runCatching { SettingsPage.valueOf(name) }.getOrNull() }
            ?: SettingsPage.Hub
    }
    var currentPageName by rememberSaveable(initialPageName) { mutableStateOf(resolvedInitialPage.name) }
    var editingProviderId by rememberSaveable { mutableStateOf<String?>(null) }
    val page = runCatching { SettingsPage.valueOf(currentPageName) }.getOrDefault(SettingsPage.Hub)

    fun navigateUp() {
        when (page) {
            SettingsPage.Hub -> onBack()
            SettingsPage.AddProvider, SettingsPage.EditProvider -> {
                editingProviderId = null
                currentPageName = SettingsPage.Providers.name
            }
            SettingsPage.DefaultModels -> currentPageName = SettingsPage.Providers.name
            SettingsPage.MemoryProfile, SettingsPage.MemoryLibrary -> {
                currentPageName = SettingsPage.Personalization.name
            }
            else -> {
                if (resolvedInitialPage != SettingsPage.Hub && page == resolvedInitialPage) {
                    onBack()
                } else {
                    currentPageName = SettingsPage.Hub.name
                }
            }
        }
    }

    BackHandler { navigateUp() }

    AnimatedContent(
        targetState = page,
        transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(140)) },
        modifier = Modifier
            .fillMaxSize()
            .background(AetherSettingsBackground),
        label = "SettingsPageTransition",
    ) { activePage ->
        when (activePage) {
            SettingsPage.Hub -> SettingsHubPage(
                settings = settings,
                personaPrefs = personaPrefs,
                webSearchSettings = webSearchSettings,
                mediaGenerationSettings = mediaGenerationSettings,
                memoryCount = memoryItems.size + profileSections.size,
                providerConfigs = providerConfigs,
                onOpenProviders = { currentPageName = SettingsPage.Providers.name },
                onOpenAddProvider = {
                    editingProviderId = null
                    currentPageName = SettingsPage.AddProvider.name
                },
                onOpenPersonalization = { currentPageName = SettingsPage.Personalization.name },
                onOpenProfile = { currentPageName = SettingsPage.MemoryProfile.name },
                onOpenWebSearch = { currentPageName = SettingsPage.WebSearch.name },
                onOpenMediaGeneration = { currentPageName = SettingsPage.MediaGeneration.name },
                onOpenGeneral = { currentPageName = SettingsPage.General.name },
                onOpenNotifications = { currentPageName = SettingsPage.Notifications.name },
                onOpenAbout = { currentPageName = SettingsPage.About.name },
                onBack = onBack,
            )

            SettingsPage.Providers -> ProvidersListPage(
                providerConfigs = providerConfigs,
                onAddProvider = {
                    editingProviderId = null
                    currentPageName = SettingsPage.AddProvider.name
                },
                onEditProvider = { id ->
                    editingProviderId = id
                    currentPageName = SettingsPage.EditProvider.name
                },
                onOpenDefaultModels = { currentPageName = SettingsPage.DefaultModels.name },
                onSetEnabled = onSetProviderEnabled,
                onBack = { currentPageName = SettingsPage.Hub.name },
            )

            SettingsPage.AddProvider -> AddProviderPage(
                existingProviderIds = providerConfigs.map { it.providerId }.toSet(),
                isFetchingModels = isFetchingModels,
                onFetchModels = onFetchModels,
                onSave = { config ->
                    onSaveProvider(config)
                    currentPageName = SettingsPage.Providers.name
                },
                onBack = { currentPageName = SettingsPage.Providers.name },
            )

            SettingsPage.EditProvider -> {
                val target = providerConfigs.firstOrNull { it.id == editingProviderId }
                if (target == null) {
                    currentPageName = SettingsPage.Providers.name
                } else {
                    EditProviderPage(
                        config = target,
                        existingProviderIds = providerConfigs.map { it.providerId }.toSet(),
                        isFetchingModels = isFetchingModels,
                        onFetchModels = onFetchModels,
                        onSave = { updated ->
                            onSaveProvider(updated)
                            editingProviderId = null
                            currentPageName = SettingsPage.Providers.name
                        },
                        onDelete = {
                            onDeleteProvider(target.id)
                            editingProviderId = null
                            currentPageName = SettingsPage.Providers.name
                        },
                        onBack = {
                            editingProviderId = null
                            currentPageName = SettingsPage.Providers.name
                        },
                    )
                }
            }

            SettingsPage.DefaultModels -> DefaultModelsPage(
                settings = settings,
                providerConfigs = providerConfigs,
                onUpdateDefaultModels = onUpdateDefaultModels,
                onBack = { currentPageName = SettingsPage.Providers.name },
            )

            SettingsPage.Personalization -> PersonalizationPage(
                systemPrompt = settings.systemPrompt,
                personaPrefs = personaPrefs,
                profileCount = profileSections.size,
                memoryCount = memoryItems.size,
                onUpdatePersonaPrefs = onUpdatePersonaPrefs,
                onOpenProfile = { currentPageName = SettingsPage.MemoryProfile.name },
                onOpenMemoryLibrary = { currentPageName = SettingsPage.MemoryLibrary.name },
                onClearAllMemories = onClearAllMemories,
                onSaveSystemPrompt = { prompt -> onUpdateSystemPrompt(prompt) },
                onBack = { currentPageName = SettingsPage.Hub.name },
            )

            SettingsPage.MemoryProfile -> MemoryProfilePage(
                sections = profileSections,
                onSaveSection = onSaveProfileSection,
                onDeleteSection = onDeleteProfileSection,
                onBack = { currentPageName = SettingsPage.Personalization.name },
            )

            SettingsPage.MemoryLibrary -> MemoryLibraryPage(
                items = memoryItems,
                onSaveItem = onSaveMemoryItem,
                onDeleteItem = onDeleteMemoryItem,
                onClearAll = onClearAllMemories,
                onBack = { currentPageName = SettingsPage.Personalization.name },
            )

            SettingsPage.WebSearch -> WebSearchSettingsPage(
                settings = webSearchSettings,
                onUpdate = onUpdateWebSearchSettings,
                onBack = { currentPageName = SettingsPage.Hub.name },
            )

            SettingsPage.MediaGeneration -> MediaGenerationSettingsPage(
                settings = mediaGenerationSettings,
                onUpdate = onUpdateMediaGenerationSettings,
                onBack = { currentPageName = SettingsPage.Hub.name },
            )

            SettingsPage.General -> GeneralSettingsPage(
                settings = settings,
                onUpdateLanguage = onUpdateLanguage,
                onUpdateThemeMode = onUpdateThemeMode,
                onBack = { currentPageName = SettingsPage.Hub.name },
            )

            SettingsPage.Notifications -> NotificationsSettingsPage(
                settings = settings,
                onUpdateBackgroundExecution = onUpdateBackgroundExecution,
                onBack = { currentPageName = SettingsPage.Hub.name },
            )

            SettingsPage.About -> AboutPage(
                onReplayOnboarding = onReplayOnboarding,
                onBack = { currentPageName = SettingsPage.Hub.name },
            )
        }
    }
}

@Composable
private fun SettingsScaffold(
    title: String,
    onBack: () -> Unit,
    trailingAction: (@Composable () -> Unit)? = null,
    bottomOverlay: (@Composable BoxScope.() -> Unit)? = null,
    bottomContentPadding: androidx.compose.ui.unit.Dp = 28.dp,
    content: @Composable () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(AetherSettingsBackground)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding(),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // ChatGPT centered title header with floating circular back & optional right action
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(60.dp)
                    .padding(horizontal = 16.dp),
            ) {
                AetherCircleButton(
                    icon = LucideIcons.ArrowLeft,
                    contentDescription = "返回",
                    onClick = onBack,
                    modifier = Modifier.align(Alignment.CenterStart),
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontSize = 17.sp,
                        fontWeight = FontWeight.SemiBold,
                    ),
                    color = AetherOnSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(horizontal = 60.dp),
                )
                if (trailingAction != null) {
                    Box(modifier = Modifier.align(Alignment.CenterEnd)) {
                        trailingAction()
                    }
                }
            }
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(24.dp),
            ) {
                content()
                Spacer(Modifier.height(bottomContentPadding))
            }
        }
        bottomOverlay?.invoke(this)
    }
}

private data class SettingsSearchEntry(
    val title: String,
    val keywords: String,
    val icon: androidx.compose.ui.graphics.vector.ImageVector,
    val trailingValue: String = "",
    val onClick: () -> Unit,
)

@Composable
private fun SettingsHubPage(
    settings: AppSettings,
    personaPrefs: PersonaAndMemoryPreferences,
    webSearchSettings: WebSearchSettings,
    mediaGenerationSettings: MediaGenerationSettings,
    memoryCount: Int,
    providerConfigs: List<LlmProviderConfig>,
    onOpenProviders: () -> Unit,
    onOpenAddProvider: () -> Unit,
    onOpenPersonalization: () -> Unit,
    onOpenProfile: () -> Unit,
    onOpenWebSearch: () -> Unit,
    onOpenMediaGeneration: () -> Unit,
    onOpenGeneral: () -> Unit,
    onOpenNotifications: () -> Unit,
    onOpenAbout: () -> Unit,
    onBack: () -> Unit,
) {
    var searchQuery by rememberSaveable { mutableStateOf("") }
    val modelCount = providerConfigs.availableModelOptions().size
    val nickname = personaPrefs.userNickname.trim()
    val profileInitial = nickname.ifBlank { "A" }.first().uppercase()
    val mediaValue = when {
        mediaGenerationSettings.imageEnabled && mediaGenerationSettings.videoEnabled -> "生图/视频"
        mediaGenerationSettings.imageEnabled -> "已配生图"
        mediaGenerationSettings.videoEnabled -> "已配视频"
        else -> "未配置"
    }
    val webSearchValue = webSearchSettings.provider.labelZh.substringBefore("（")
    val notifyValue = if (settings.keepTasksRunningInBackground || settings.notifyOnTaskCompletion) {
        "已开启"
    } else {
        "已关闭"
    }
    val customizeSubtitle = if (personaPrefs.memoryEnabled) {
        "个性、记忆（$memoryCount 条）、系统提示词"
    } else {
        "个性、记忆、系统提示词等"
    }

    val allSearchEntries = remember(
        nickname,
        modelCount,
        settings.language,
        settings.themeMode,
        mediaValue,
        webSearchValue,
        notifyValue,
    ) {
        listOf(
            SettingsSearchEntry("个人资料", "账户 昵称 画像 profile account", LucideIcons.User, nickname.ifBlank { "未设置" }, onOpenProfile),
            SettingsSearchEntry("模型与服务商", "api key provider model openai deepseek claude gemini", LucideIcons.Blocks, "$modelCount 个模型", onOpenProviders),
            SettingsSearchEntry("自定义 Aether", "个性 记忆 提示词 prompt memory persona", LucideIcons.Brain, "", onOpenPersonalization),
            SettingsSearchEntry("常规", "语言 主题 浅色 深色 跟随系统 theme language general", LucideIcons.Settings, settings.language.displayLabel(), onOpenGeneral),
            SettingsSearchEntry("图片与视频生成", "画图 生图 视频 image video media api", LucideIcons.ImagePlay, mediaValue, onOpenMediaGeneration),
            SettingsSearchEntry("联网搜索与配图", "搜索 search web tavily exa", LucideIcons.Globe, webSearchValue, onOpenWebSearch),
            SettingsSearchEntry("通知与后台", "后台 前台服务 提醒 通知 notification background", LucideIcons.Bell, notifyValue, onOpenNotifications),
            SettingsSearchEntry("关于", "版本 引导 about version onboarding", LucideIcons.Info, "v${BuildConfig.VERSION_NAME}", onOpenAbout),
        )
    }
    val trimmedQuery = searchQuery.trim().lowercase()
    val filteredEntries = remember(allSearchEntries, trimmedQuery) {
        if (trimmedQuery.isBlank()) emptyList()
        else allSearchEntries.filter {
            it.title.lowercase().contains(trimmedQuery) || it.keywords.lowercase().contains(trimmedQuery)
        }
    }

    SettingsScaffold(
        title = stringResource(R.string.settings_title),
        onBack = onBack,
        trailingAction = {
            AetherCircleButton(
                icon = LucideIcons.Info,
                contentDescription = stringResource(R.string.settings_about),
                onClick = onOpenAbout,
            )
        },
        bottomContentPadding = 92.dp,
        bottomOverlay = {
            // Bottom fade + floating "搜索设置" pill matching ChatGPT Settings screenshot
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            colorStops = arrayOf(
                                0.0f to Color.Transparent,
                                0.45f to AetherSettingsBackground.copy(alpha = 0.88f),
                                1.0f to AetherSettingsBackground,
                            ),
                        ),
                    )
                    .padding(start = 24.dp, end = 24.dp, top = 16.dp, bottom = 14.dp),
            ) {
                val pillShape = RoundedCornerShape(999.dp)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .shadow(
                            elevation = 10.dp,
                            shape = pillShape,
                            ambientColor = AetherShadowColor,
                            spotColor = AetherShadowColor,
                        )
                        .clip(pillShape)
                        .background(AetherFloatingControl)
                        .border(0.5.dp, AetherFloatingControlBorder, pillShape)
                        .padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        imageVector = LucideIcons.Search,
                        contentDescription = null,
                        tint = AetherTextTertiary,
                        modifier = Modifier.size(20.dp),
                    )
                    Box(
                        modifier = Modifier.weight(1f),
                        contentAlignment = Alignment.CenterStart,
                    ) {
                        if (searchQuery.isEmpty()) {
                            Text(
                                text = "搜索设置",
                                style = MaterialTheme.typography.bodyLarge.copy(fontSize = 16.sp),
                                color = AetherPlaceholder,
                            )
                        }
                        BasicTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyLarge.copy(
                                fontSize = 16.sp,
                                color = AetherOnSurface,
                            ),
                            cursorBrush = SolidColor(AetherOnSurface),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    if (searchQuery.isNotEmpty()) {
                        Icon(
                            imageVector = LucideIcons.X,
                            contentDescription = "清除",
                            tint = AetherTextTertiary,
                            modifier = Modifier
                                .size(18.dp)
                                .clickable { searchQuery = "" },
                        )
                    }
                }
            }
        },
    ) {
        if (trimmedQuery.isNotBlank()) {
            if (filteredEntries.isEmpty()) {
                SettingsCardGroup {
                    Text(
                        text = "未找到匹配的设置项",
                        style = MaterialTheme.typography.bodyMedium,
                        color = AetherTextTertiary,
                        modifier = Modifier.padding(20.dp),
                    )
                }
            } else {
                SettingsCardGroup {
                    filteredEntries.forEachIndexed { idx, entry ->
                        SettingsNavRow(
                            icon = entry.icon,
                            title = entry.title,
                            trailingValue = entry.trailingValue,
                            onClick = entry.onClick,
                        )
                        if (idx < filteredEntries.lastIndex) CardDivider()
                    }
                }
            }
        } else {
            // Card 1: Profile & Models (mirrors ChatGPT's Account / Switch / Upgrade card)
            SettingsCardGroup {
                SettingsNavRow(
                    leadingContent = {
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(AetherPrimary),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = profileInitial,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 13.sp,
                                ),
                                color = AetherOnPrimary,
                            )
                        }
                    },
                    title = "个人资料",
                    trailingValue = nickname.ifBlank { "未设置" },
                    onClick = onOpenProfile,
                )
                CardDivider()
                SettingsNavRow(
                    icon = LucideIcons.Blocks,
                    title = "模型与服务商",
                    trailingValue = "$modelCount 个模型",
                    onClick = onOpenProviders,
                )
                if (modelCount == 0) {
                    CardDivider()
                    SettingsNavRow(
                        icon = LucideIcons.Sparkle,
                        title = "配置模型服务商",
                        accentHighlight = true,
                        onClick = onOpenAddProvider,
                    )
                }
            }

            // Card 2: Standalone featured "自定义 Aether" card (mirrors ChatGPT's "自定义 ChatGPT")
            SettingsCardGroup {
                SettingsNavRow(
                    icon = LucideIcons.Brain,
                    title = "自定义 Aether",
                    subtitle = customizeSubtitle,
                    onClick = onOpenPersonalization,
                )
            }

            // Card 3: Core functional settings
            SettingsCardGroup {
                SettingsNavRow(
                    icon = LucideIcons.Settings,
                    title = stringResource(R.string.settings_general),
                    trailingValue = settings.language.displayLabel(),
                    onClick = onOpenGeneral,
                )
                CardDivider()
                SettingsNavRow(
                    icon = LucideIcons.ImagePlay,
                    title = "图片与视频生成",
                    trailingValue = mediaValue,
                    onClick = onOpenMediaGeneration,
                )
                CardDivider()
                SettingsNavRow(
                    icon = LucideIcons.Globe,
                    title = "联网搜索与配图",
                    trailingValue = webSearchValue,
                    onClick = onOpenWebSearch,
                )
                CardDivider()
                SettingsNavRow(
                    icon = LucideIcons.Bell,
                    title = "通知与后台",
                    trailingValue = notifyValue,
                    onClick = onOpenNotifications,
                )
                CardDivider()
                SettingsNavRow(
                    icon = LucideIcons.Info,
                    title = stringResource(R.string.settings_about),
                    trailingValue = "v${BuildConfig.VERSION_NAME}",
                    onClick = onOpenAbout,
                )
            }
        }
    }
}

@Composable
private fun ProvidersListPage(
    providerConfigs: List<LlmProviderConfig>,
    onAddProvider: () -> Unit,
    onEditProvider: (String) -> Unit,
    onOpenDefaultModels: () -> Unit,
    onSetEnabled: (String, Boolean) -> Unit,
    onBack: () -> Unit,
) {
    SettingsScaffold(
        title = "模型与服务商",
        onBack = onBack,
        trailingAction = {
            AetherCircleButton(
                icon = LucideIcons.Plus,
                contentDescription = "Add provider",
                onClick = onAddProvider,
            )
        },
    ) {
        SettingsCardGroup {
            SettingsNavRow(
                icon = LucideIcons.Sparkle,
                title = stringResource(R.string.settings_default_models),
                subtitle = "主对话模型与自动标题模型",
                onClick = onOpenDefaultModels,
            )
        }

        if (providerConfigs.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(AetherSurface)
                    .padding(24.dp),
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "尚未配置模型服务商",
                        style = MaterialTheme.typography.titleMedium,
                        color = AetherOnSurface,
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "点击右上角 + 添加 OpenAI / Anthropic / Gemini 或中转 API Key",
                        style = MaterialTheme.typography.bodySmall,
                        color = AetherOnSurfaceVariant,
                    )
                    Spacer(Modifier.height(14.dp))
                    Button(onClick = onAddProvider) {
                        Text("添加服务商")
                    }
                }
            }
        } else {
            SettingsCardGroup {
                providerConfigs.forEachIndexed { index, config ->
                    val def = PiProviderCatalog.resolve(config.piProviderId)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onEditProvider(config.id) }
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        ProviderBrandIconBadge(
                            provider = def,
                            badgeSize = 40.dp,
                            iconSize = 24.dp,
                            cornerRadius = 11.dp,
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = config.name.ifBlank { def.displayName },
                                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                                color = AetherOnSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "${config.enabledModelIds.size.coerceAtLeast(if (config.modelId.isNotBlank()) 1 else 0)} 个模型 · ${config.baseUrl.removePrefix("https://").removePrefix("http://")}",
                                style = MaterialTheme.typography.bodySmall,
                                color = AetherOnSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Switch(
                            checked = config.isEnabled,
                            onCheckedChange = { enabled -> onSetEnabled(config.id, enabled) },
                        )
                    }
                    if (index < providerConfigs.lastIndex) {
                        CardDivider()
                    }
                }
            }
        }
    }
}

@Composable
private fun AddProviderPage(
    existingProviderIds: Set<String>,
    isFetchingModels: Boolean,
    onFetchModels: (LlmProviderConfig, (List<String>) -> Unit) -> Unit,
    onSave: (LlmProviderConfig) -> Unit,
    onBack: () -> Unit,
) {
    val formState = rememberProviderFormState(existingConfig = null)
    SettingsScaffold(
        title = "添加服务商",
        onBack = onBack,
    ) {
        AddProviderWizard(
            state = formState,
            existingProviderIds = existingProviderIds,
            isFetchingModels = isFetchingModels,
            onFetchModels = onFetchModels,
            authState = PiProviderAuthState(),
            onStartProviderLogin = { _, _, _, _ -> },
            onSubmitAuthPrompt = { _, _, _ -> },
            onClearAuthState = {},
            onSave = onSave,
        )
    }
}

@Composable
private fun EditProviderPage(
    config: LlmProviderConfig,
    existingProviderIds: Set<String>,
    isFetchingModels: Boolean,
    onFetchModels: (LlmProviderConfig, (List<String>) -> Unit) -> Unit,
    onSave: (LlmProviderConfig) -> Unit,
    onDelete: () -> Unit,
    onBack: () -> Unit,
) {
    val formState = rememberProviderFormState(existingConfig = config)
    var showDeleteDialog by remember { mutableStateOf(false) }

    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = { Text("删除服务商") },
            text = { Text("确定要删除「${config.name}」及其模型配置吗？") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteDialog = false
                        onDelete()
                    },
                ) {
                    Text("删除", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }) { Text("取消") }
            },
        )
    }

    SettingsScaffold(
        title = config.name.ifBlank { "编辑服务商" },
        onBack = onBack,
        trailingAction = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { showDeleteDialog = true }) {
                    Icon(
                        imageVector = LucideIcons.Trash2,
                        contentDescription = "Delete",
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(20.dp),
                    )
                }
                TextButton(
                    enabled = formState.isValid(existingProviderIds),
                    onClick = { onSave(formState.buildConfig()) },
                ) {
                    Text("保存", fontWeight = FontWeight.SemiBold)
                }
            }
        },
    ) {
        ProviderConfigurationForm(
            state = formState,
            existingProviderIds = existingProviderIds,
            isFetchingModels = isFetchingModels,
            onFetchModels = onFetchModels,
        )
    }
}

@Composable
private fun DefaultModelsPage(
    settings: AppSettings,
    providerConfigs: List<LlmProviderConfig>,
    onUpdateDefaultModels: (chat: String, title: String) -> Unit,
    onBack: () -> Unit,
) {
    val options = remember(providerConfigs) { providerConfigs.availableModelOptions() }
    val selectedChatKey = remember(settings, providerConfigs) {
        resolveDefaultChatModelKey(settings, providerConfigs)
    }
    val selectedTitleKey = remember(settings, providerConfigs) {
        resolveDefaultTitleModelKey(settings, providerConfigs)
    }

    SettingsScaffold(
        title = stringResource(R.string.settings_default_models),
        onBack = onBack,
    ) {
        Text(
            text = "默认主对话模型",
            style = MaterialTheme.typography.titleSmall,
            color = AetherOnSurfaceVariant,
            modifier = Modifier.padding(horizontal = 4.dp),
        )
        ModelOptionListCard(
            options = options,
            selectedKey = selectedChatKey,
            includeDisabledOption = false,
            onSelect = { key -> onUpdateDefaultModels(key, settings.defaultTitleModelKey) },
        )

        Text(
            text = "轻量辅助模型（自动生成对话标题）",
            style = MaterialTheme.typography.titleSmall,
            color = AetherOnSurfaceVariant,
            modifier = Modifier.padding(horizontal = 4.dp),
        )
        ModelOptionListCard(
            options = options,
            selectedKey = selectedTitleKey,
            includeDisabledOption = true,
            onSelect = { key -> onUpdateDefaultModels(settings.defaultChatModelKey, key) },
        )
    }
}

@Composable
private fun ModelOptionListCard(
    options: List<ProviderModelOption>,
    selectedKey: String,
    includeDisabledOption: Boolean,
    onSelect: (String) -> Unit,
) {
    SettingsCardGroup {
        if (includeDisabledOption) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onSelect(DisabledAuxiliaryModelKey) }
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "关闭自动标题",
                    style = MaterialTheme.typography.bodyLarge,
                    color = AetherOnSurface,
                    modifier = Modifier.weight(1f),
                )
                if (selectedKey == DisabledAuxiliaryModelKey) {
                    Icon(LucideIcons.Check, contentDescription = null, tint = AetherAccent, modifier = Modifier.size(20.dp))
                }
            }
            if (options.isNotEmpty()) CardDivider()
        }
        if (options.isEmpty()) {
            Text(
                text = "请先在服务商中启用至少一个模型",
                style = MaterialTheme.typography.bodyMedium,
                color = AetherOnSurfaceVariant,
                modifier = Modifier.padding(16.dp),
            )
        } else {
            options.forEachIndexed { index, option ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSelect(option.key) }
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AndroidModelBrandIcon(
                        modelId = option.modelId,
                        fallbackProviderId = option.piProviderId,
                        badgeSize = 30.dp,
                        iconSize = 20.dp,
                        cornerRadius = 8.dp,
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = option.modelId,
                            style = MaterialTheme.typography.bodyLarge,
                            color = AetherOnSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = option.providerName,
                            style = MaterialTheme.typography.bodySmall,
                            color = AetherOnSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    if (option.key == selectedKey) {
                        Icon(
                            imageVector = LucideIcons.Check,
                            contentDescription = "Selected",
                            tint = AetherAccent,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
                if (index < options.lastIndex) CardDivider()
            }
        }
    }
}

@Composable
private fun PersonalizationPage(
    systemPrompt: String,
    personaPrefs: PersonaAndMemoryPreferences,
    profileCount: Int,
    memoryCount: Int,
    onUpdatePersonaPrefs: ((PersonaAndMemoryPreferences) -> PersonaAndMemoryPreferences) -> Unit,
    onOpenProfile: () -> Unit,
    onOpenMemoryLibrary: () -> Unit,
    onClearAllMemories: () -> Unit,
    onSaveSystemPrompt: (String) -> Unit,
    onBack: () -> Unit,
) {
    var nicknameDraft by remember(personaPrefs.userNickname) { mutableStateOf(TextFieldValue(personaPrefs.userNickname)) }
    var aboutDraft by remember(personaPrefs.userAboutMe) { mutableStateOf(TextFieldValue(personaPrefs.userAboutMe)) }
    var promptDraft by remember(systemPrompt) { mutableStateOf(TextFieldValue(systemPrompt)) }
    var confirmClear by remember { mutableStateOf(false) }

    fun saveDrafts() {
        onUpdatePersonaPrefs {
            it.copy(
                userNickname = nicknameDraft.text.trim(),
                userAboutMe = aboutDraft.text.trim(),
            )
        }
        onSaveSystemPrompt(promptDraft.text)
    }

    BackHandler {
        saveDrafts()
        onBack()
    }

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text("彻底清空全部记忆") },
            text = { Text("将永久删除所有个人画像与长期记忆条目，不可恢复。确定继续吗？") },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmClear = false
                        onClearAllMemories()
                    },
                ) { Text("清空", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { confirmClear = false }) { Text("取消") }
            },
        )
    }

    SettingsScaffold(
        title = "个性化与记忆",
        onBack = {
            saveDrafts()
            onBack()
        },
        trailingAction = {
            TextButton(onClick = { saveDrafts() }) {
                Text("保存", fontWeight = FontWeight.SemiBold)
            }
        },
    ) {
        Text(
            text = "无感长期记忆",
            style = MaterialTheme.typography.titleSmall,
            color = AetherOnSurfaceVariant,
            modifier = Modifier.padding(horizontal = 4.dp),
        )
        SettingsCardGroup {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                SettingsToggleRow(
                    title = "启用长期记忆",
                    subtitle = "本地 SQLite 静默融合你的习惯与背景，零显式读取操作，不存密钥",
                    checked = personaPrefs.memoryEnabled,
                    onCheckedChange = { enabled ->
                        onUpdatePersonaPrefs { it.copy(memoryEnabled = enabled) }
                    },
                )
                SettingsToggleRow(
                    title = "对话后自动学习习惯",
                    subtitle = "回合结束后在后台静默提炼长期偏好并更新画像",
                    checked = personaPrefs.autoLearnMemories,
                    onCheckedChange = { enabled ->
                        onUpdatePersonaPrefs { it.copy(autoLearnMemories = enabled) }
                    },
                )
            }
            CardDivider()
            SettingsNavRow(
                icon = LucideIcons.User,
                title = "个人画像（常驻记忆）",
                subtitle = "$profileCount 个维度 · 每次对话开局自动生效",
                onClick = onOpenProfile,
            )
            CardDivider()
            SettingsNavRow(
                icon = LucideIcons.Brain,
                title = "长期记忆库",
                subtitle = "$memoryCount 条记录 · 支持搜索、编辑与永久擦除",
                onClick = onOpenMemoryLibrary,
            )
        }

        Text(
            text = "人格与输出风格",
            style = MaterialTheme.typography.titleSmall,
            color = AetherOnSurfaceVariant,
            modifier = Modifier.padding(horizontal = 4.dp),
        )
        SettingsCardGroup {
            PersonaPreset.entries.forEachIndexed { index, preset ->
                SettingsChoiceRow(
                    title = preset.labelZh,
                    subtitle = preset.subtitleZh,
                    selected = personaPrefs.personaPreset == preset,
                    onClick = { onUpdatePersonaPrefs { it.copy(personaPreset = preset) } },
                )
                if (index < PersonaPreset.entries.lastIndex) CardDivider()
            }
        }

        SettingsCardGroup {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Text("回复篇幅", style = MaterialTheme.typography.labelLarge, color = AetherOnSurface)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ResponseLengthStyle.entries.forEach { style ->
                        FilterChip(
                            selected = personaPrefs.responseLength == style,
                            onClick = { onUpdatePersonaPrefs { it.copy(responseLength = style) } },
                            label = { Text(style.labelZh) },
                        )
                    }
                }
                Text("语气温度", style = MaterialTheme.typography.labelLarge, color = AetherOnSurface)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ToneWarmthStyle.entries.forEach { tone ->
                        FilterChip(
                            selected = personaPrefs.toneStyle == tone,
                            onClick = { onUpdatePersonaPrefs { it.copy(toneStyle = tone) } },
                            label = { Text(tone.labelZh) },
                        )
                    }
                }
                SettingsToggleRow(
                    title = "ChatGPT 视觉排版增强",
                    subtitle = "自动使用分节、对比表格与 Mermaid 架构/路线图，避免大段文字墙",
                    checked = personaPrefs.richVisualFormattingEnabled,
                    onCheckedChange = { enabled ->
                        onUpdatePersonaPrefs { it.copy(richVisualFormattingEnabled = enabled) }
                    },
                )
            }
        }

        SettingsCardGroup {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                ChatGptTextField(
                    label = "怎么称呼你",
                    value = nicknameDraft,
                    placeholder = "例如：老罗、Alex",
                    onValueChange = { nicknameDraft = it },
                )
                ChatGptTextField(
                    label = "关于我（初始背景偏好）",
                    value = aboutDraft,
                    minLines = 3,
                    placeholder = "例如：我是 Android 开发者，偏好简洁直接的中文回答，常用 Kotlin 和 Jetpack Compose……",
                    onValueChange = { aboutDraft = it },
                )
                ChatGptTextField(
                    label = "自定义系统指令",
                    value = promptDraft,
                    minLines = 4,
                    placeholder = "附加固定要求（支持 {{current_date}}、{{timezone}}）",
                    onValueChange = { promptDraft = it },
                )
            }
        }

        if (profileCount > 0 || memoryCount > 0) {
            TextButton(
                onClick = { confirmClear = true },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("彻底清空全部个人画像与记忆", color = MaterialTheme.colorScheme.error)
            }
        }
    }
}

@Composable
private fun MemoryProfilePage(
    sections: List<UserProfileSectionEntity>,
    onSaveSection: (String, String, String) -> Unit,
    onDeleteSection: (String) -> Unit,
    onBack: () -> Unit,
) {
    val sectionMap = remember(sections) { sections.associateBy { it.sectionKey } }
    var editingKey by remember { mutableStateOf<ProfileSectionKey?>(null) }
    var editingText by remember { mutableStateOf(TextFieldValue("")) }

    editingKey?.let { key ->
        AlertDialog(
            onDismissRequest = { editingKey = null },
            title = { Text(key.titleZh) },
            text = {
                ChatGptTextField(
                    label = "常驻画像内容",
                    value = editingText,
                    minLines = 4,
                    placeholder = "留空保存即清除该维度",
                    onValueChange = { editingText = it },
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val value = editingText.text.trim()
                        if (value.isBlank()) {
                            onDeleteSection(key.key)
                        } else {
                            onSaveSection(key.key, key.titleZh, value)
                        }
                        editingKey = null
                    },
                ) { Text("保存") }
            },
            dismissButton = {
                TextButton(onClick = { editingKey = null }) { Text("取消") }
            },
        )
    }

    SettingsScaffold(
        title = "个人画像（常驻）",
        onBack = onBack,
    ) {
        Text(
            text = "以下维度会作为稳定背景静默融入每次新对话开局，让助手自然记住你的长期习惯。",
            style = MaterialTheme.typography.bodySmall,
            color = AetherOnSurfaceVariant,
            modifier = Modifier.padding(horizontal = 4.dp),
        )
        SettingsCardGroup {
            ProfileSectionKey.entries.forEachIndexed { index, key ->
                val existing = sectionMap[key.key]
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            editingText = TextFieldValue(existing?.content.orEmpty())
                            editingKey = key
                        }
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = key.titleZh,
                            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                            color = AetherOnSurface,
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = existing?.content?.ifBlank { null } ?: "暂未记录（点击手动补充或等待对话自动学习）",
                            style = MaterialTheme.typography.bodySmall,
                            color = AetherOnSurfaceVariant,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Icon(
                        imageVector = LucideIcons.Pencil,
                        contentDescription = "Edit",
                        tint = AetherOnSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                    )
                }
                if (index < ProfileSectionKey.entries.lastIndex) CardDivider()
            }
        }
    }
}

@Composable
private fun MemoryLibraryPage(
    items: List<MemoryItemEntity>,
    onSaveItem: (String?, MemoryItemType, String, String) -> Unit,
    onDeleteItem: (String) -> Unit,
    onClearAll: () -> Unit,
    onBack: () -> Unit,
) {
    var searchQuery by remember { mutableStateOf(TextFieldValue("")) }
    var showEditor by remember { mutableStateOf(false) }
    var editingItem by remember { mutableStateOf<MemoryItemEntity?>(null) }
    var titleDraft by remember { mutableStateOf(TextFieldValue("")) }
    var contentDraft by remember { mutableStateOf(TextFieldValue("")) }
    var selectedType by remember { mutableStateOf(MemoryItemType.Preference) }
    var confirmClear by remember { mutableStateOf(false) }

    val filtered = remember(items, searchQuery.text) {
        val q = searchQuery.text.trim().lowercase()
        if (q.isBlank()) items else items.filter {
            it.title.lowercase().contains(q) || it.content.lowercase().contains(q)
        }
    }

    if (showEditor) {
        AlertDialog(
            onDismissRequest = { showEditor = false },
            title = { Text(if (editingItem == null) "新增长期记忆" else "编辑记忆") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(MemoryItemType.Preference, MemoryItemType.Fact, MemoryItemType.Workflow).forEach { type ->
                            FilterChip(
                                selected = selectedType == type,
                                onClick = { selectedType = type },
                                label = { Text(type.labelZh) },
                            )
                        }
                    }
                    ChatGptTextField(
                        label = "标题",
                        value = titleDraft,
                        placeholder = "例如：代码回复偏好",
                        onValueChange = { titleDraft = it },
                    )
                    ChatGptTextField(
                        label = "记忆内容",
                        value = contentDraft,
                        minLines = 3,
                        placeholder = "清晰描述一条需要记住的事实或习惯",
                        onValueChange = { contentDraft = it },
                    )
                }
            },
            confirmButton = {
                TextButton(
                    enabled = titleDraft.text.isNotBlank() && contentDraft.text.isNotBlank(),
                    onClick = {
                        onSaveItem(
                            editingItem?.id,
                            selectedType,
                            titleDraft.text.trim(),
                            contentDraft.text.trim(),
                        )
                        showEditor = false
                    },
                ) { Text("保存") }
            },
            dismissButton = {
                TextButton(onClick = { showEditor = false }) { Text("取消") }
            },
        )
    }

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text("清空全部记忆") },
            text = { Text("将永久删除全部画像与 ${items.size} 条记忆记录，不可撤销。") },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmClear = false
                        onClearAll()
                    },
                ) { Text("彻底清空", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { confirmClear = false }) { Text("取消") }
            },
        )
    }

    SettingsScaffold(
        title = "长期记忆库 (${items.size})",
        onBack = onBack,
        trailingAction = {
            Row {
                IconButton(
                    onClick = {
                        editingItem = null
                        selectedType = MemoryItemType.Preference
                        titleDraft = TextFieldValue("")
                        contentDraft = TextFieldValue("")
                        showEditor = true
                    },
                ) {
                    Icon(LucideIcons.Plus, contentDescription = "Add memory", tint = AetherOnSurface, modifier = Modifier.size(21.dp))
                }
                if (items.isNotEmpty()) {
                    IconButton(onClick = { confirmClear = true }) {
                        Icon(LucideIcons.Trash2, contentDescription = "Clear all", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(20.dp))
                    }
                }
            }
        },
    ) {
        SettingsCardGroup {
            Box(modifier = Modifier.padding(12.dp)) {
                ChatGptTextField(
                    label = "搜索记忆",
                    value = searchQuery,
                    placeholder = "输入关键词筛选…",
                    onValueChange = { searchQuery = it },
                )
            }
        }

        if (filtered.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(AetherSurface)
                    .padding(24.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = if (items.isEmpty()) "暂无长期记忆，正常聊天后会自动无感沉淀，或点右上角 + 手动添加" else "没有匹配的记忆",
                    style = MaterialTheme.typography.bodyMedium,
                    color = AetherOnSurfaceVariant,
                )
            }
        } else {
            SettingsCardGroup {
                filtered.forEachIndexed { index, item ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                editingItem = item
                                selectedType = MemoryItemType.fromStorage(item.type)
                                titleDraft = TextFieldValue(item.title)
                                contentDraft = TextFieldValue(item.content)
                                showEditor = true
                            }
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = item.title,
                                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                                color = AetherOnSurface,
                            )
                            Spacer(Modifier.height(3.dp))
                            Text(
                                text = item.content,
                                style = MaterialTheme.typography.bodySmall,
                                color = AetherOnSurfaceVariant,
                            )
                        }
                        IconButton(onClick = { onDeleteItem(item.id) }) {
                            Icon(
                                imageVector = LucideIcons.Trash2,
                                contentDescription = "Delete",
                                tint = AetherOnSurfaceVariant,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                    if (index < filtered.lastIndex) CardDivider()
                }
            }
        }
    }
}

@Composable
private fun WebSearchSettingsPage(
    settings: WebSearchSettings,
    onUpdate: ((WebSearchSettings) -> WebSearchSettings) -> Unit,
    onBack: () -> Unit,
) {
    var apiKeyDraft by remember(settings.apiKey) { mutableStateOf(TextFieldValue(settings.apiKey)) }
    var baseUrlDraft by remember(settings.customBaseUrl) { mutableStateOf(TextFieldValue(settings.customBaseUrl)) }

    fun saveWebSearchDrafts() {
        onUpdate {
            it.copy(
                apiKey = apiKeyDraft.text.trim(),
                customBaseUrl = baseUrlDraft.text.trim(),
            )
        }
    }

    BackHandler {
        saveWebSearchDrafts()
        onBack()
    }

    SettingsScaffold(
        title = "联网搜索与配图",
        onBack = {
            saveWebSearchDrafts()
            onBack()
        },
        trailingAction = {
            TextButton(
                onClick = {
                    saveWebSearchDrafts()
                    onBack()
                },
            ) { Text("保存", fontWeight = FontWeight.SemiBold) }
        },
    ) {
        SettingsCardGroup {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                SettingsToggleRow(
                    title = "新对话默认开启联网搜索",
                    subtitle = "也可在聊天输入框「+」菜单里随时单次开关",
                    checked = settings.enabledByDefault,
                    onCheckedChange = { checked -> onUpdate { it.copy(enabledByDefault = checked) } },
                )
                SettingsToggleRow(
                    title = "交互式富媒体卡片",
                    subtitle = "允许 AI 在回复中渲染时间轴、单选/多选问卷、对比卡与来源配图画廊",
                    checked = settings.autoVisualRichness,
                    onCheckedChange = { checked -> onUpdate { it.copy(autoVisualRichness = checked) } },
                )
            }
        }

        Text(
            text = "搜索引擎",
            style = MaterialTheme.typography.titleSmall,
            color = AetherOnSurfaceVariant,
            modifier = Modifier.padding(horizontal = 4.dp),
        )
        SettingsCardGroup {
            WebSearchProvider.entries.forEachIndexed { index, provider ->
                SettingsChoiceRow(
                    title = provider.labelZh,
                    subtitle = provider.subtitleZh,
                    selected = settings.provider == provider,
                    onClick = { onUpdate { it.copy(provider = provider) } },
                )
                if (index < WebSearchProvider.entries.lastIndex) CardDivider()
            }
        }

        if (settings.provider.requiresApiKey) {
            SettingsCardGroup {
                Box(modifier = Modifier.padding(16.dp)) {
                    ChatGptTextField(
                        label = "${settings.provider.name} API Key",
                        value = apiKeyDraft,
                        isSecret = true,
                        placeholder = "输入 API Key",
                        onValueChange = { apiKeyDraft = it },
                    )
                }
            }
        }
        if (settings.provider == WebSearchProvider.SearXNG) {
            SettingsCardGroup {
                Box(modifier = Modifier.padding(16.dp)) {
                    ChatGptTextField(
                        label = "SearXNG 实例地址",
                        value = baseUrlDraft,
                        placeholder = "例如：https://search.example.com",
                        onValueChange = { baseUrlDraft = it },
                    )
                }
            }
        }
    }
}

@Composable
private fun MediaGenerationSettingsPage(
    settings: MediaGenerationSettings,
    onUpdate: ((MediaGenerationSettings) -> MediaGenerationSettings) -> Unit,
    onBack: () -> Unit,
) {
    var imgBaseUrl by remember(settings.imageBaseUrl) { mutableStateOf(TextFieldValue(settings.imageBaseUrl)) }
    var imgApiKey by remember(settings.imageApiKey) { mutableStateOf(TextFieldValue(settings.imageApiKey)) }
    var imgModelId by remember(settings.imageModelId) { mutableStateOf(TextFieldValue(settings.imageModelId)) }

    var vidBaseUrl by remember(settings.videoBaseUrl) { mutableStateOf(TextFieldValue(settings.videoBaseUrl)) }
    var vidApiKey by remember(settings.videoApiKey) { mutableStateOf(TextFieldValue(settings.videoApiKey)) }
    var vidModelId by remember(settings.videoModelId) { mutableStateOf(TextFieldValue(settings.videoModelId)) }

    fun saveAll() {
        onUpdate {
            it.copy(
                imageBaseUrl = imgBaseUrl.text.trim(),
                imageApiKey = imgApiKey.text.trim(),
                imageModelId = imgModelId.text.trim().ifBlank { it.imageModelId },
                videoBaseUrl = vidBaseUrl.text.trim(),
                videoApiKey = vidApiKey.text.trim(),
                videoModelId = vidModelId.text.trim().ifBlank { it.videoModelId },
            )
        }
    }

    BackHandler {
        saveAll()
        onBack()
    }

    SettingsScaffold(
        title = "图片与视频生成 API",
        onBack = {
            saveAll()
            onBack()
        },
        trailingAction = {
            TextButton(onClick = { saveAll() }) {
                Text("保存", color = AetherPrimary)
            }
        },
    ) {
        Text(
            text = "配置后，在普通聊天中直接说“帮我画一张…”或“生成一段视频…”，主对话模型会自动撰写高质量提示词并调用对应 API。",
            style = MaterialTheme.typography.bodySmall,
            color = AetherOnSurfaceVariant,
            modifier = Modifier.padding(horizontal = 4.dp),
        )

        // ==================== AI 生图配置 ====================
        Text(
            text = "AI 生图 API",
            style = MaterialTheme.typography.titleSmall,
            color = AetherOnSurfaceVariant,
            modifier = Modifier.padding(horizontal = 4.dp),
        )
        SettingsCardGroup {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                SettingsToggleRow(
                    title = "启用对话内 AI 生图与改图",
                    subtitle = "支持文生图及基于聊天图片连续修改",
                    checked = settings.imageEnabled,
                    onCheckedChange = { checked -> onUpdate { it.copy(imageEnabled = checked) } },
                )
                if (settings.imageEnabled) {
                    SettingsToggleRow(
                        title = "复用已配置的对话服务商 Key",
                        subtitle = "留空下方 API Key 时自动使用同品牌对话 Key",
                        checked = settings.imageReuseChatProvider,
                        onCheckedChange = { checked -> onUpdate { it.copy(imageReuseChatProvider = checked) } },
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        MediaProviderPresets.imagePresets.forEach { preset ->
                            FilterChip(
                                selected = settings.imageProviderId == preset.id,
                                onClick = {
                                    imgBaseUrl = TextFieldValue(preset.defaultBaseUrl)
                                    imgModelId = TextFieldValue(preset.defaultModelId)
                                    onUpdate {
                                        it.copy(
                                            imageProviderId = preset.id,
                                            imageProtocol = preset.imageProtocol,
                                            imageBaseUrl = preset.defaultBaseUrl,
                                            imageModelId = preset.defaultModelId,
                                        )
                                    }
                                },
                                leadingIcon = {
                                    ProviderBrandIcon(
                                        providerId = preset.brandProviderId,
                                        contentDescription = preset.displayName,
                                        modifier = Modifier.size(16.dp),
                                    )
                                },
                                label = { Text(preset.displayName, maxLines = 1) },
                            )
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        ImageGenProtocol.entries.forEach { proto ->
                            FilterChip(
                                selected = settings.imageProtocol == proto,
                                onClick = { onUpdate { it.copy(imageProtocol = proto) } },
                                label = { Text(proto.displayName) },
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        ModelBrandIconBadge(
                            modelId = imgModelId.text,
                            fallbackProviderId = settings.imageProviderId,
                            badgeSize = 36.dp,
                            iconSize = 22.dp,
                            cornerRadius = 10.dp,
                        )
                        Box(modifier = Modifier.weight(1f)) {
                            ChatGptTextField(
                                label = "生图模型 ID",
                                value = imgModelId,
                                placeholder = "gpt-image-1 / dall-e-3 / flux-1.1-pro",
                                onValueChange = { imgModelId = it },
                            )
                        }
                    }

                    val activeImagePreset = MediaProviderPresets.imagePresets.firstOrNull { it.id == settings.imageProviderId }
                    if (activeImagePreset != null && activeImagePreset.suggestedModels.isNotEmpty()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            activeImagePreset.suggestedModels.forEach { model ->
                                FilterChip(
                                    selected = imgModelId.text.trim() == model,
                                    onClick = {
                                        imgModelId = TextFieldValue(model)
                                        onUpdate { it.copy(imageModelId = model) }
                                    },
                                    leadingIcon = {
                                        ModelBrandIcon(
                                            modelId = model,
                                            fallbackProviderId = settings.imageProviderId,
                                            modifier = Modifier.size(14.dp),
                                        )
                                    },
                                    label = { Text(model) },
                                )
                            }
                        }
                    }

                    ChatGptTextField(
                        label = "生图接口 Base URL",
                        value = imgBaseUrl,
                        placeholder = "https://api.openai.com/v1",
                        onValueChange = { imgBaseUrl = it },
                    )
                    ChatGptTextField(
                        label = if (settings.imageReuseChatProvider) "专用生图 API Key（可选）" else "生图 API Key",
                        value = imgApiKey,
                        isSecret = true,
                        placeholder = if (settings.imageReuseChatProvider) "留空则复用对话服务商 Key" else "sk-...",
                        onValueChange = { imgApiKey = it },
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        listOf("1024x1024" to "1:1 方图", "1536x1024" to "16:9 横图", "1024x1536" to "9:16 竖图").forEach { (sz, label) ->
                            FilterChip(
                                selected = settings.imageDefaultSize == sz,
                                onClick = { onUpdate { it.copy(imageDefaultSize = sz) } },
                                label = { Text(label) },
                            )
                        }
                    }
                }
            }
        }

        // ==================== AI 生视频配置 ====================
        Text(
            text = "AI 生视频 API",
            style = MaterialTheme.typography.titleSmall,
            color = AetherOnSurfaceVariant,
            modifier = Modifier.padding(horizontal = 4.dp),
        )
        SettingsCardGroup {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                SettingsToggleRow(
                    title = "启用对话内 AI 生视频",
                    subtitle = "异步提交并轮询进度，完成后在气泡内直接播放",
                    checked = settings.videoEnabled,
                    onCheckedChange = { checked -> onUpdate { it.copy(videoEnabled = checked) } },
                )
                if (settings.videoEnabled) {
                    SettingsToggleRow(
                        title = "复用已配置的对话服务商 Key",
                        subtitle = "留空下方 API Key 时自动使用同品牌对话 Key",
                        checked = settings.videoReuseChatProvider,
                        onCheckedChange = { checked -> onUpdate { it.copy(videoReuseChatProvider = checked) } },
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        MediaProviderPresets.videoPresets.forEach { preset ->
                            FilterChip(
                                selected = settings.videoProviderId == preset.id,
                                onClick = {
                                    vidBaseUrl = TextFieldValue(preset.defaultBaseUrl)
                                    vidModelId = TextFieldValue(preset.defaultModelId)
                                    onUpdate {
                                        it.copy(
                                            videoProviderId = preset.id,
                                            videoProtocol = preset.videoProtocol,
                                            videoBaseUrl = preset.defaultBaseUrl,
                                            videoModelId = preset.defaultModelId,
                                        )
                                    }
                                },
                                leadingIcon = {
                                    ProviderBrandIcon(
                                        providerId = preset.brandProviderId,
                                        contentDescription = preset.displayName,
                                        modifier = Modifier.size(16.dp),
                                    )
                                },
                                label = { Text(preset.displayName, maxLines = 1) },
                            )
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        VideoGenProtocol.entries.forEach { proto ->
                            FilterChip(
                                selected = settings.videoProtocol == proto,
                                onClick = { onUpdate { it.copy(videoProtocol = proto) } },
                                label = { Text(proto.displayName) },
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        ModelBrandIconBadge(
                            modelId = vidModelId.text,
                            fallbackProviderId = settings.videoProviderId,
                            badgeSize = 36.dp,
                            iconSize = 22.dp,
                            cornerRadius = 10.dp,
                        )
                        Box(modifier = Modifier.weight(1f)) {
                            ChatGptTextField(
                                label = "生视频模型 ID",
                                value = vidModelId,
                                placeholder = "sora-2 / MiniMax-Hailuo-02 / cogvideox-3",
                                onValueChange = { vidModelId = it },
                            )
                        }
                    }

                    ChatGptTextField(
                        label = "视频接口 Base URL",
                        value = vidBaseUrl,
                        placeholder = "https://api.openai.com/v1",
                        onValueChange = { vidBaseUrl = it },
                    )
                    ChatGptTextField(
                        label = if (settings.videoReuseChatProvider) "专用视频 API Key（可选）" else "视频 API Key",
                        value = vidApiKey,
                        isSecret = true,
                        placeholder = if (settings.videoReuseChatProvider) "留空则复用对话服务商 Key" else "sk-...",
                        onValueChange = { vidApiKey = it },
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        listOf("16:9", "9:16", "1:1").forEach { ratio ->
                            FilterChip(
                                selected = settings.videoDefaultAspectRatio == ratio,
                                onClick = { onUpdate { it.copy(videoDefaultAspectRatio = ratio) } },
                                label = { Text(ratio) },
                            )
                        }
                        listOf(5, 10).forEach { sec ->
                            FilterChip(
                                selected = settings.videoDefaultDurationSec == sec,
                                onClick = { onUpdate { it.copy(videoDefaultDurationSec = sec) } },
                                label = { Text("${sec}秒") },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GeneralSettingsPage(
    settings: AppSettings,
    onUpdateLanguage: (AppLanguage) -> Unit,
    onUpdateThemeMode: (AppThemeMode) -> Unit,
    onBack: () -> Unit,
) {
    SettingsScaffold(
        title = stringResource(R.string.settings_general),
        onBack = onBack,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = "外观主题",
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 14.sp),
                color = AetherTextTertiary,
                modifier = Modifier.padding(horizontal = 16.dp),
            )
            SettingsCardGroup {
                AppThemeMode.entries.forEachIndexed { index, mode ->
                    SettingsChoiceRow(
                        title = mode.displayLabel(),
                        selected = settings.themeMode == mode,
                        onClick = { onUpdateThemeMode(mode) },
                    )
                    if (index < AppThemeMode.entries.lastIndex) CardDivider()
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = "界面语言",
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 14.sp),
                color = AetherTextTertiary,
                modifier = Modifier.padding(horizontal = 16.dp),
            )
            SettingsCardGroup {
                listOf(AppLanguage.SimplifiedChinese, AppLanguage.English).forEachIndexed { index, lang ->
                    SettingsChoiceRow(
                        title = lang.displayLabel(),
                        selected = settings.language == lang,
                        onClick = { onUpdateLanguage(lang) },
                    )
                    if (index == 0) CardDivider()
                }
            }
        }
    }
}

@Composable
private fun NotificationsSettingsPage(
    settings: AppSettings,
    onUpdateBackgroundExecution: (Boolean, Boolean) -> Unit,
    onBack: () -> Unit,
) {
    SettingsScaffold(
        title = "通知与后台",
        onBack = onBack,
    ) {
        SettingsCardGroup {
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
                SettingsToggleRow(
                    title = "后台保持生成",
                    subtitle = "切换应用时通过前台服务保持流式回复不中断",
                    checked = settings.keepTasksRunningInBackground,
                    onCheckedChange = { checked ->
                        onUpdateBackgroundExecution(checked, settings.notifyOnTaskCompletion)
                    },
                )
            }
            CardDivider()
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
                SettingsToggleRow(
                    title = "完成时发送通知",
                    subtitle = "后台回复完成后推送提醒",
                    checked = settings.notifyOnTaskCompletion,
                    onCheckedChange = { checked ->
                        onUpdateBackgroundExecution(settings.keepTasksRunningInBackground, checked)
                    },
                )
            }
        }
    }
}

@Composable
private fun AboutPage(
    onReplayOnboarding: () -> Unit,
    onBack: () -> Unit,
) {
    SettingsScaffold(
        title = stringResource(R.string.settings_about),
        onBack = onBack,
    ) {
        SettingsCardGroup {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                DetailLine(label = "版本", value = "v${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
                DetailLine(label = "架构", value = "Pure Native Android (Kotlin + Jetpack Compose)")
            }
        }
        SettingsCardGroup {
            SettingsNavRow(
                icon = LucideIcons.Sparkle,
                title = "重新体验初始引导",
                subtitle = "重新打开欢迎与模型配置向导",
                onClick = onReplayOnboarding,
            )
        }
    }
}

private fun AppLanguage.displayLabel(): String = when (this) {
    AppLanguage.SimplifiedChinese -> "简体中文"
    AppLanguage.English -> "English"
    AppLanguage.Persian -> "فارسی"
    AppLanguage.Russian -> "Русский"
}

private fun AppThemeMode.displayLabel(): String = when (this) {
    AppThemeMode.System -> "跟随系统"
    AppThemeMode.Light -> "浅色模式"
    AppThemeMode.Dark -> "深色模式"
}
