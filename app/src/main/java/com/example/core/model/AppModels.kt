package com.example.core.model

enum class AppLanguage(val code: String) {
    SYSTEM("system"),
    DE("de"),
    EN("en")
}

enum class ThemeMode(val key: String) {
    SYSTEM("system"),
    DARK("dark"),
    LIGHT("light")
}

enum class TerminalSchemeId(val key: String) {
    UBUNTU_DARK("ubuntu_dark"),
    OBSIDIAN("obsidian"),
    SOLARIZED_LIGHT("solarized_light"),
    PHOSPHOR("phosphor"),
    NORD("nord")
}

enum class CursorStyle(val key: String) {
    BLOCK("block"),
    UNDERLINE("underline"),
    BAR("bar")
}

enum class EnvStatus {
    NOT_INITIALIZED,
    INITIALIZING,
    STOPPED,
    STARTING,
    RUNNING,
    RESTARTING,
    ERROR
}

enum class LineType {
    STDOUT,
    STDERR,
    SYSTEM,
    COMMAND,
    PROMPT_INFO
}

data class TerminalLine(
    val id: Long,
    val text: String,
    val type: LineType = LineType.STDOUT
)

data class TerminalSessionState(
    val id: String,
    val title: String,
    val workingDirDisplay: String = "~",
    val workingDirPath: String = "",
    val lines: List<TerminalLine> = emptyList(),
    val commandHistory: List<String> = emptyList(),
    val isCommandRunning: Boolean = false,
    val isActiveProcess: Boolean = false,
    val exitCode: Int? = null,
    val createdAt: Long = System.currentTimeMillis()
)

data class AppPreferences(
    val isSetupComplete: Boolean = false,
    val linuxUsername: String = "ubuntu",
    val language: AppLanguage = AppLanguage.SYSTEM,
    val themeMode: ThemeMode = ThemeMode.DARK,
    val terminalScheme: TerminalSchemeId = TerminalSchemeId.UBUNTU_DARK,
    val fontSizeSp: Float = 13.5f,
    val cursorStyle: CursorStyle = CursorStyle.BLOCK,
    val showExtraKeys: Boolean = true,
    val autoStartEnv: Boolean = true,
    val backgroundServiceEnabled: Boolean = false,
    val hapticsEnabled: Boolean = true,
    val grantedStorageUri: String? = null,
    val grantedStorageLabel: String? = null
)

data class DeviceReport(
    val primaryAbi: String,
    val supportedAbis: List<String>,
    val isArm64: Boolean,
    val androidVersion: String,
    val sdkInt: Int,
    val targetSdk: Int,
    val deviceModel: String,
    val cpuCores: Int,
    val freeStorageMb: Long,
    val totalStorageMb: Long,
    val totalRamMb: Long,
    val isRootedDetected: Boolean,
    val rootfsExists: Boolean,
    val rootfsSizeKb: Long,
    val nativeShAvailable: Boolean,
    val prootBundled: Boolean
)

data class StorageFolderInfo(
    val uriString: String,
    val displayName: String,
    val accessible: Boolean,
    val itemCount: Int
)

enum class AppScreen {
    SETUP,
    TERMINAL,
    SETTINGS,
    LIMITATIONS,
    LICENSES
}

data class InstallProgress(
    val stepIndex: Int = 0,
    val totalSteps: Int = 5,
    val progress: Float = 0f,
    val logLines: List<String> = emptyList(),
    val isRunning: Boolean = false,
    val isComplete: Boolean = false,
    val errorMessage: String? = null
)
