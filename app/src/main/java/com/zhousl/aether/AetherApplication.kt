package com.zhousl.aether

import android.app.Application
import android.content.Context
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import com.zhousl.aether.browser.NativeBrowserController
import com.zhousl.aether.data.AetherDiagnosticLogger
import com.zhousl.aether.data.ChatRepository
import com.zhousl.aether.data.ChatStateStore
import com.zhousl.aether.data.NativeChatOrchestrator
import com.zhousl.aether.data.PersonaPreferencesRepository
import com.zhousl.aether.data.SettingsRepository
import com.zhousl.aether.document.NativeDocumentEngine
import com.zhousl.aether.llm.NativeLlmClient
import com.zhousl.aether.media.MediaGenerationPreferencesRepository
import com.zhousl.aether.media.NativeMediaGenClient
import com.zhousl.aether.memory.MemoryRepository
import com.zhousl.aether.memory.NativeMemoryDatabase
import com.zhousl.aether.memory.SeamlessMemoryEngine
import com.zhousl.aether.web.NativeWebSearchEngine
import com.zhousl.aether.web.WebSearchPreferencesRepository
import java.io.File
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class AetherApplication : Application() {
    val uiSession by lazy(LazyThreadSafetyMode.NONE) { AetherUiSession() }
    val runtime: AetherAppRuntime by lazy(LazyThreadSafetyMode.NONE) {
        AetherAppRuntime(this)
    }

    override fun onCreate() {
        super.onCreate()
        runtime.initialize()
    }
}

class AetherAppRuntime(
    private val application: AetherApplication,
) {
    val diagnosticLogger = AetherDiagnosticLogger(application)
    private val appScope = CoroutineScope(
        SupervisorJob() +
            Dispatchers.Default +
            CoroutineExceptionHandler { _, throwable ->
                diagnosticLogger.exception(
                    category = "coroutine",
                    event = "uncaught_exception",
                    throwable = throwable,
                )
            },
    )

    val settingsRepository = SettingsRepository(application)
    val personaPreferencesRepository = PersonaPreferencesRepository(application)
    val webSearchPreferencesRepository = WebSearchPreferencesRepository(application)
    val webSearchEngine = NativeWebSearchEngine()
    val mediaGenerationPreferencesRepository = MediaGenerationPreferencesRepository(application)
    val mediaGenClient = NativeMediaGenClient(
        outputDir = File(application.filesDir, "generated_media"),
    )
    val documentEngine = NativeDocumentEngine(
        context = application,
        outputDir = File(application.filesDir, "generated_documents"),
    )
    val browserController = NativeBrowserController()
    val memoryDatabase = NativeMemoryDatabase.getInstance(application)
    val memoryRepository = MemoryRepository(memoryDatabase)
    val chatRepository = ChatRepository(application)
    val chatStateStore = ChatStateStore(
        scope = appScope,
        chatRepository = chatRepository,
    )
    val notificationController = AetherNotificationController(application)
    val llmClient = NativeLlmClient()
    val memoryEngine = SeamlessMemoryEngine(
        repository = memoryRepository,
        llmClient = llmClient,
    )
    val sessionExecutionManager = NativeChatOrchestrator(
        application = application,
        scope = appScope,
        chatStateStore = chatStateStore,
        chatRepository = chatRepository,
        settingsRepository = settingsRepository,
        personaPreferencesRepository = personaPreferencesRepository,
        webSearchPreferencesRepository = webSearchPreferencesRepository,
        webSearchEngine = webSearchEngine,
        mediaGenerationPreferencesRepository = mediaGenerationPreferencesRepository,
        mediaGenClient = mediaGenClient,
        documentEngine = documentEngine,
        browserController = browserController,
        memoryEngine = memoryEngine,
        llmClient = llmClient,
        notificationController = notificationController,
        diagnosticLogger = diagnosticLogger,
    )

    fun initialize() {
        notificationController.ensureChannels()
        AppForegroundTracker.initialize()
        appScope.launch {
            settingsRepository.initializeLanguageIfNeeded()
            val settings = settingsRepository.settings.first()
            AetherLocaleManager.apply(settings.language)
        }
    }
}

object AppForegroundTracker : DefaultLifecycleObserver {
    @Volatile
    private var initialized = false
    private val _isForeground = MutableStateFlow(true)
    val isForeground: StateFlow<Boolean> = _isForeground.asStateFlow()

    fun initialize() {
        if (initialized) return
        synchronized(this) {
            if (initialized) return
            ProcessLifecycleOwner.get().lifecycle.addObserver(this)
            initialized = true
        }
    }

    override fun onStart(owner: LifecycleOwner) {
        _isForeground.value = true
    }

    override fun onStop(owner: LifecycleOwner) {
        _isForeground.value = false
    }
}

val Context.aetherRuntime: AetherAppRuntime
    get() = (applicationContext as AetherApplication).runtime
