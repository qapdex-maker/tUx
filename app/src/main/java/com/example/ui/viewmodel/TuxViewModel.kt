package com.example.ui.viewmodel

import android.app.Application
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.data.PreferencesStore
import com.example.core.data.SessionRepository
import com.example.core.i18n.resolveStrings
import com.example.core.model.AppLanguage
import com.example.core.model.AppPreferences
import com.example.core.model.AppScreen
import com.example.core.model.CursorStyle
import com.example.core.model.DeviceReport
import com.example.core.model.EnvStatus
import com.example.core.model.InstallProgress
import com.example.core.model.LineType
import com.example.core.model.TerminalLine
import com.example.core.model.TerminalSchemeId
import com.example.core.model.TerminalSessionState
import com.example.core.model.ThemeMode
import com.example.core.runtime.DeviceInspector
import com.example.core.runtime.EnvironmentPaths
import com.example.core.runtime.ShellEngine
import com.example.core.runtime.UbuntuInstaller
import com.example.core.service.TerminalSessionService
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID
import java.util.concurrent.atomic.AtomicLong

data class TuxUiState(
    val isLoaded: Boolean = false,
    val currentScreen: AppScreen = AppScreen.SETUP,
    val preferences: AppPreferences = AppPreferences(),
    val envStatus: EnvStatus = EnvStatus.NOT_INITIALIZED,
    val envErrorMessage: String? = null,
    val deviceReport: DeviceReport? = null,
    val installProgress: InstallProgress = InstallProgress(),
    val sessions: List<TerminalSessionState> = emptyList(),
    val activeSessionId: String? = null,
    val showResetConfirmDialog: Boolean = false,
    val lastToastMessage: String? = null,
    val rootfsPathDisplay: String = ""
) {
    val activeSession: TerminalSessionState?
        get() = sessions.firstOrNull { it.id == activeSessionId } ?: sessions.firstOrNull()
}

class TuxViewModel(application: Application) : AndroidViewModel(application) {

    private val context = application.applicationContext
    private val paths = EnvironmentPaths(context)
    private val inspector = DeviceInspector(context, paths)
    private val installer = UbuntuInstaller(paths)
    private val shellEngine = ShellEngine(context, paths, inspector)
    private val preferencesStore = PreferencesStore(context)
    private val sessionRepository = SessionRepository(paths)

    private val lineIdCounter = AtomicLong(1L)
    private val commandJobs = mutableMapOf<String, Job>()
    private val screenStack = ArrayDeque<AppScreen>()

    private val _uiState = MutableStateFlow(
        TuxUiState(
            deviceReport = inspector.inspect(),
            rootfsPathDisplay = paths.rootfsDir.absolutePath
        )
    )
    val uiState: StateFlow<TuxUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            val initialPrefs = preferencesStore.preferencesFlow.first()
            val initialized = paths.isInitialized()
            val startScreen = if (initialPrefs.isSetupComplete && initialized) {
                AppScreen.TERMINAL
            } else {
                AppScreen.SETUP
            }

            _uiState.update {
                it.copy(
                    isLoaded = true,
                    preferences = initialPrefs,
                    currentScreen = startScreen,
                    deviceReport = inspector.inspect(),
                    envStatus = if (initialized) {
                        if (initialPrefs.autoStartEnv) EnvStatus.RUNNING else EnvStatus.STOPPED
                    } else {
                        EnvStatus.NOT_INITIALIZED
                    }
                )
            }

            if (startScreen == AppScreen.TERMINAL) {
                restoreOrCreateInitialSession(initialPrefs)
                if (initialPrefs.backgroundServiceEnabled && initialPrefs.autoStartEnv) {
                    TerminalSessionService.start(context, _uiState.value.sessions.size.coerceAtLeast(1))
                }
            }

            // Keep preferences synchronized
            preferencesStore.preferencesFlow.collect { prefs ->
                _uiState.update { it.copy(preferences = prefs) }
            }
        }
    }

    private suspend fun restoreOrCreateInitialSession(prefs: AppPreferences) {
        val persisted = sessionRepository.load()
        if (persisted.sessions.isNotEmpty()) {
            val maxId = persisted.sessions
                .flatMap { it.lines }
                .maxOfOrNull { it.id } ?: 0L
            lineIdCounter.set(maxId + 1L)
            val activeId = persisted.activeSessionId
                ?.takeIf { id -> persisted.sessions.any { it.id == id } }
                ?: persisted.sessions.first().id

            _uiState.update {
                it.copy(
                    sessions = persisted.sessions,
                    activeSessionId = activeId
                )
            }
        } else {
            createNewSession(prefs.linuxUsername, select = true)
        }
    }

    fun navigateTo(screen: AppScreen) {
        val current = _uiState.value.currentScreen
        if (current == screen) return
        if (screen != AppScreen.SETUP) {
            screenStack.addLast(current)
        } else {
            screenStack.clear()
        }
        _uiState.update {
            it.copy(
                currentScreen = screen,
                deviceReport = inspector.inspect()
            )
        }
    }

    fun navigateBack(): Boolean {
        val previous = if (screenStack.isNotEmpty()) screenStack.removeLast() else null
        if (previous != null) {
            _uiState.update { it.copy(currentScreen = previous) }
            return true
        }
        return false
    }

    fun refreshDiagnostics() {
        _uiState.update { it.copy(deviceReport = inspector.inspect()) }
    }

    fun clearToast() {
        _uiState.update { it.copy(lastToastMessage = null) }
    }

    fun showToast(message: String) {
        _uiState.update { it.copy(lastToastMessage = message) }
    }

    // ---- Setup & Environment Lifecycle ----

    fun startInstallation(rawUsername: String) {
        val sanitized = EnvironmentPaths.sanitizeUsername(rawUsername)
        val strings = resolveStrings(_uiState.value.preferences.language)

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    envStatus = EnvStatus.INITIALIZING,
                    envErrorMessage = null,
                    installProgress = InstallProgress(
                        stepIndex = 0,
                        progress = 0.05f,
                        isRunning = true,
                        isComplete = false,
                        errorMessage = null
                    )
                )
            }

            val result = installer.install(sanitized, strings.isGerman) { event ->
                _uiState.update { state ->
                    state.copy(
                        installProgress = state.installProgress.copy(
                            stepIndex = event.stepIndex,
                            progress = event.progress,
                            logLines = state.installProgress.logLines + event.message
                        )
                    )
                }
            }

            result.onSuccess { username ->
                preferencesStore.setSetupComplete(true, username)
                _uiState.update { state ->
                    state.copy(
                        envStatus = EnvStatus.RUNNING,
                        deviceReport = inspector.inspect(),
                        installProgress = state.installProgress.copy(
                            isRunning = false,
                            isComplete = true,
                            progress = 1f
                        )
                    )
                }
            }.onFailure { err ->
                _uiState.update { state ->
                    state.copy(
                        envStatus = EnvStatus.ERROR,
                        envErrorMessage = err.message,
                        installProgress = state.installProgress.copy(
                            isRunning = false,
                            errorMessage = err.message ?: "Installation failed"
                        )
                    )
                }
            }
        }
    }

    fun finishSetupAndOpenTerminal() {
        val username = _uiState.value.preferences.linuxUsername
        viewModelScope.launch {
            if (_uiState.value.sessions.isEmpty()) {
                createNewSession(username, select = true)
            }
            screenStack.clear()
            _uiState.update {
                it.copy(
                    currentScreen = AppScreen.TERMINAL,
                    envStatus = EnvStatus.RUNNING
                )
            }
            if (_uiState.value.preferences.backgroundServiceEnabled) {
                TerminalSessionService.start(context, _uiState.value.sessions.size.coerceAtLeast(1))
            }
        }
    }

    fun startEnvironment() {
        val prefs = _uiState.value.preferences
        viewModelScope.launch {
            _uiState.update { it.copy(envStatus = EnvStatus.STARTING, envErrorMessage = null) }
            if (!paths.isInitialized()) {
                startInstallation(prefs.linuxUsername)
                return@launch
            }
            if (_uiState.value.sessions.isEmpty()) {
                createNewSession(prefs.linuxUsername, select = true)
            } else {
                appendSystemLineToActive(
                    if (resolveStrings(prefs.language).isGerman) "Ubuntu-Umgebung gestartet."
                    else "Ubuntu environment started."
                )
            }
            _uiState.update { it.copy(envStatus = EnvStatus.RUNNING) }
            if (prefs.backgroundServiceEnabled) {
                TerminalSessionService.start(context, _uiState.value.sessions.size.coerceAtLeast(1))
            }
        }
    }

    fun stopEnvironment() {
        commandJobs.values.forEach { it.cancel() }
        commandJobs.clear()
        shellEngine.cancelAll()
        TerminalSessionService.stop(context)

        val strings = resolveStrings(_uiState.value.preferences.language)
        appendSystemLineToActive(
            if (strings.isGerman) "Ubuntu-Umgebung beendet. Laufende Prozesse wurden gestoppt."
            else "Ubuntu environment stopped. Active processes terminated."
        )
        _uiState.update { state ->
            state.copy(
                envStatus = EnvStatus.STOPPED,
                sessions = state.sessions.map { it.copy(isCommandRunning = false) }
            )
        }
        persistSessions()
    }

    fun restartEnvironment() {
        viewModelScope.launch {
            val strings = resolveStrings(_uiState.value.preferences.language)
            _uiState.update { it.copy(envStatus = EnvStatus.RESTARTING) }
            commandJobs.values.forEach { it.cancel() }
            commandJobs.clear()
            shellEngine.cancelAll()
            appendSystemLineToActive(
                if (strings.isGerman) "Starte Ubuntu-Umgebung neu…"
                else "Restarting Ubuntu environment…"
            )
            _uiState.update { state ->
                state.copy(
                    envStatus = EnvStatus.RUNNING,
                    sessions = state.sessions.map { it.copy(isCommandRunning = false) }
                )
            }
            if (_uiState.value.preferences.backgroundServiceEnabled) {
                TerminalSessionService.start(context, _uiState.value.sessions.size.coerceAtLeast(1))
            }
            persistSessions()
        }
    }

    fun setResetDialogVisible(visible: Boolean) {
        _uiState.update { it.copy(showResetConfirmDialog = visible) }
    }

    fun confirmResetAndReinstall() {
        viewModelScope.launch {
            _uiState.update { it.copy(showResetConfirmDialog = false) }
            commandJobs.values.forEach { it.cancel() }
            commandJobs.clear()
            shellEngine.cancelAll()
            TerminalSessionService.stop(context)

            sessionRepository.clear()
            installer.resetAndDeleteAll()
            val username = _uiState.value.preferences.linuxUsername
            preferencesStore.setSetupComplete(false, username)
            screenStack.clear()

            _uiState.update {
                it.copy(
                    sessions = emptyList(),
                    activeSessionId = null,
                    envStatus = EnvStatus.NOT_INITIALIZED,
                    installProgress = InstallProgress(),
                    currentScreen = AppScreen.SETUP,
                    deviceReport = inspector.inspect()
                )
            }
        }
    }

    // ---- Session / Tab Management ----

    fun createNewSession(
        username: String = _uiState.value.preferences.linuxUsername,
        select: Boolean = true
    ) {
        val strings = resolveStrings(_uiState.value.preferences.language)
        val homeDir = paths.homeDirFor(username).also { if (!it.exists()) it.mkdirs() }
        val nextIndex = _uiState.value.sessions.size + 1
        val newId = UUID.randomUUID().toString()
        val banner = listOf(
            TerminalLine(lineIdCounter.getAndIncrement(), "\u001B[1;33m${strings.welcomeBannerLine1}\u001B[0m", LineType.SYSTEM),
            TerminalLine(lineIdCounter.getAndIncrement(), strings.welcomeBannerLine2, LineType.SYSTEM),
            TerminalLine(lineIdCounter.getAndIncrement(), strings.welcomeBannerLine3, LineType.SYSTEM)
        )
        val session = TerminalSessionState(
            id = newId,
            title = "bash $nextIndex",
            workingDirDisplay = "~",
            workingDirPath = homeDir.absolutePath,
            lines = banner
        )
        _uiState.update { state ->
            state.copy(
                sessions = state.sessions + session,
                activeSessionId = if (select) newId else state.activeSessionId
            )
        }
        if (_uiState.value.preferences.backgroundServiceEnabled && _uiState.value.envStatus == EnvStatus.RUNNING) {
            TerminalSessionService.start(context, _uiState.value.sessions.size)
        }
        persistSessions()
    }

    fun selectSession(sessionId: String) {
        _uiState.update { it.copy(activeSessionId = sessionId) }
        persistSessions()
    }

    fun closeSession(sessionId: String) {
        commandJobs.remove(sessionId)?.cancel()
        shellEngine.cancelSession(sessionId)

        val remaining = _uiState.value.sessions.filterNot { it.id == sessionId }
        if (remaining.isEmpty()) {
            _uiState.update { it.copy(sessions = emptyList(), activeSessionId = null) }
            createNewSession(select = true)
            return
        }
        val nextActive = if (_uiState.value.activeSessionId == sessionId) {
            remaining.last().id
        } else {
            _uiState.value.activeSessionId
        }
        _uiState.update { it.copy(sessions = remaining, activeSessionId = nextActive) }
        persistSessions()
    }

    // ---- Command Execution ----

    fun executeCommand(rawCommand: String) {
        val state = _uiState.value
        val session = state.activeSession ?: return
        if (state.envStatus != EnvStatus.RUNNING) {
            val strings = resolveStrings(state.preferences.language)
            showToast(strings.envStoppedBanner)
            return
        }

        val command = rawCommand.trim()
        val username = state.preferences.linuxUsername
        val strings = resolveStrings(state.preferences.language)
        val promptHeader = "$username@tux-ubuntu:${session.workingDirDisplay}$ $command"

        updateSession(session.id) { s ->
            val updatedHistory = if (command.isNotEmpty() && s.commandHistory.lastOrNull() != command) {
                (s.commandHistory + command).takeLast(60)
            } else {
                s.commandHistory
            }
            s.copy(
                lines = (s.lines + TerminalLine(lineIdCounter.getAndIncrement(), promptHeader, LineType.COMMAND))
                    .takeLast(MAX_BUFFER_LINES),
                commandHistory = updatedHistory,
                isCommandRunning = command.isNotEmpty()
            )
        }

        if (command.isEmpty()) {
            persistSessions()
            return
        }

        commandJobs[session.id]?.cancel()
        val job = viewModelScope.launch {
            val result = shellEngine.executeCommand(
                sessionId = session.id,
                rawCommand = command,
                currentDirPath = session.workingDirPath,
                username = username,
                isGerman = strings.isGerman,
                grantedStorageUri = state.preferences.grantedStorageUri,
                onOutput = { chunk ->
                    updateSession(session.id) { s ->
                        s.copy(
                            lines = (s.lines + TerminalLine(
                                lineIdCounter.getAndIncrement(),
                                chunk.text,
                                chunk.type
                            )).takeLast(MAX_BUFFER_LINES)
                        )
                    }
                }
            )

            if (result.clearScreen) {
                clearSessionBuffer(session.id)
            } else if (result.requestExit) {
                closeSession(session.id)
                return@launch
            } else {
                updateSession(session.id) { s ->
                    s.copy(
                        workingDirPath = result.newWorkingDir,
                        workingDirDisplay = paths.displayPath(result.newWorkingDir, username),
                        isCommandRunning = false,
                        exitCode = result.exitCode
                    )
                }
            }
            commandJobs.remove(session.id)
            persistSessions()
        }
        commandJobs[session.id] = job
    }

    fun interruptActiveCommand() {
        val active = _uiState.value.activeSession ?: return
        commandJobs.remove(active.id)?.cancel()
        shellEngine.cancelSession(active.id)
        updateSession(active.id) { s ->
            s.copy(
                isCommandRunning = false,
                lines = (s.lines + TerminalLine(lineIdCounter.getAndIncrement(), "^C", LineType.SYSTEM))
                    .takeLast(MAX_BUFFER_LINES)
            )
        }
        persistSessions()
    }

    fun clearActiveSession() {
        val active = _uiState.value.activeSession ?: return
        clearSessionBuffer(active.id)
        persistSessions()
    }

    private fun clearSessionBuffer(sessionId: String) {
        updateSession(sessionId) { it.copy(lines = emptyList(), isCommandRunning = false) }
    }

    private fun appendSystemLineToActive(text: String) {
        val active = _uiState.value.activeSession ?: return
        updateSession(active.id) { s ->
            s.copy(
                lines = (s.lines + TerminalLine(lineIdCounter.getAndIncrement(), text, LineType.SYSTEM))
                    .takeLast(MAX_BUFFER_LINES)
            )
        }
    }

    private fun updateSession(sessionId: String, transform: (TerminalSessionState) -> TerminalSessionState) {
        _uiState.update { state ->
            state.copy(
                sessions = state.sessions.map { if (it.id == sessionId) transform(it) else it }
            )
        }
    }

    private fun persistSessions() {
        val state = _uiState.value
        viewModelScope.launch {
            sessionRepository.save(state.activeSessionId, state.sessions)
        }
    }

    // ---- Preferences & SAF Storage ----

    fun setLanguage(language: AppLanguage) {
        viewModelScope.launch { preferencesStore.setLanguage(language) }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { preferencesStore.setThemeMode(mode) }
    }

    fun setTerminalScheme(scheme: TerminalSchemeId) {
        viewModelScope.launch { preferencesStore.setTerminalScheme(scheme) }
    }

    fun setFontSize(sizeSp: Float) {
        viewModelScope.launch { preferencesStore.setFontSize(sizeSp.coerceIn(11f, 22f)) }
    }

    fun setCursorStyle(style: CursorStyle) {
        viewModelScope.launch { preferencesStore.setCursorStyle(style) }
    }

    fun setShowExtraKeys(show: Boolean) {
        viewModelScope.launch { preferencesStore.setShowExtraKeys(show) }
    }

    fun setAutoStartEnv(enabled: Boolean) {
        viewModelScope.launch { preferencesStore.setAutoStartEnv(enabled) }
    }

    fun setHapticsEnabled(enabled: Boolean) {
        viewModelScope.launch { preferencesStore.setHapticsEnabled(enabled) }
    }

    fun setBackgroundServiceEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesStore.setBackgroundServiceEnabled(enabled)
            if (enabled && _uiState.value.envStatus == EnvStatus.RUNNING) {
                TerminalSessionService.start(context, _uiState.value.sessions.size.coerceAtLeast(1))
            } else {
                TerminalSessionService.stop(context)
            }
        }
    }

    fun onStorageFolderSelected(treeUri: Uri?) {
        if (treeUri == null) return
        try {
            val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            context.contentResolver.takePersistableUriPermission(treeUri, flags)
        } catch (_: SecurityException) {
            // Fall back to read-only if provider denies write persist
            try {
                context.contentResolver.takePersistableUriPermission(
                    treeUri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            } catch (_: Exception) {
            }
        }
        val label = try {
            DocumentsContract.getTreeDocumentId(treeUri).substringAfter(':', treeUri.lastPathSegment ?: "folder")
        } catch (_: Exception) {
            treeUri.lastPathSegment ?: "Selected Folder"
        }
        viewModelScope.launch {
            preferencesStore.setGrantedStorage(treeUri.toString(), label)
        }
    }

    fun revokeStorageFolder() {
        val currentUri = _uiState.value.preferences.grantedStorageUri
        if (!currentUri.isNullOrBlank()) {
            try {
                context.contentResolver.releasePersistableUriPermission(
                    Uri.parse(currentUri),
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                )
            } catch (_: Exception) {
            }
        }
        viewModelScope.launch {
            preferencesStore.setGrantedStorage(null, null)
        }
    }

    override fun onCleared() {
        super.onCleared()
        commandJobs.values.forEach { it.cancel() }
        shellEngine.cancelAll()
    }

    companion object {
        private const val MAX_BUFFER_LINES = 500
    }
}
