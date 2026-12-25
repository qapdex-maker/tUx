package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.core.i18n.LocalAppStrings
import com.example.core.model.AppLanguage
import com.example.core.model.AppPreferences
import com.example.core.model.CursorStyle
import com.example.core.model.DeviceReport
import com.example.core.model.EnvStatus
import com.example.core.model.TerminalSchemeId
import com.example.core.model.ThemeMode
import com.example.ui.components.InfoBadge
import com.example.ui.components.KeyValueRow
import com.example.ui.components.SectionCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusDot
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.TerminalAmber
import com.example.ui.theme.TerminalMint
import com.example.ui.theme.TerminalSchemes
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    preferences: AppPreferences,
    envStatus: EnvStatus,
    deviceReport: DeviceReport?,
    rootfsPath: String,
    showResetDialog: Boolean,
    onBack: () -> Unit,
    onStartEnv: () -> Unit,
    onStopEnv: () -> Unit,
    onRestartEnv: () -> Unit,
    onShowResetDialog: (Boolean) -> Unit,
    onConfirmReset: () -> Unit,
    onOpenLimitations: () -> Unit,
    onOpenLicenses: () -> Unit,
    onThemeChange: (ThemeMode) -> Unit,
    onLanguageChange: (AppLanguage) -> Unit,
    onSchemeChange: (TerminalSchemeId) -> Unit,
    onFontSizeChange: (Float) -> Unit,
    onCursorStyleChange: (CursorStyle) -> Unit,
    onExtraKeysToggle: (Boolean) -> Unit,
    onAutoStartToggle: (Boolean) -> Unit,
    onBackgroundServiceToggle: (Boolean) -> Unit,
    onHapticsToggle: (Boolean) -> Unit,
    onStorageSelected: (android.net.Uri?) -> Unit,
    onRevokeStorage: () -> Unit
) {
    val strings = LocalAppStrings.current
    val context = LocalContext.current

    BackHandler(onBack = onBack)

    val folderLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) onStorageSelected(uri)
    }

    val notifLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        onBackgroundServiceToggle(granted)
    }

    val statusText = when (envStatus) {
        EnvStatus.RUNNING -> strings.statusRunning
        EnvStatus.STOPPED -> strings.statusStopped
        EnvStatus.STARTING -> strings.statusStarting
        EnvStatus.RESTARTING -> strings.statusRestarting
        EnvStatus.ERROR -> strings.statusError
        EnvStatus.INITIALIZING -> strings.setupInstallingLabel
        EnvStatus.NOT_INITIALIZED -> strings.statusUninitialized
    }

    if (showResetDialog) {
        AlertDialog(
            onDismissRequest = { onShowResetDialog(false) },
            title = { Text(strings.envReinstallDialogTitle) },
            text = { Text(strings.envReinstallDialogBody) },
            confirmButton = {
                Button(
                    onClick = onConfirmReset,
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.testTag("settings_confirm_reset_button")
                ) {
                    Text(strings.reset)
                }
            },
            dismissButton = {
                TextButton(onClick = { onShowResetDialog(false) }) {
                    Text(strings.cancel)
                }
            }
        )
    }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text(strings.settingsTitle, style = MaterialTheme.typography.titleLarge) },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("settings_back_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = strings.back)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 680.dp)
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Environment Section
                SectionHeader(strings.secEnvironment)
                SectionCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            StatusDot(envStatus)
                            Text(strings.envStatusLabel, style = MaterialTheme.typography.titleMedium)
                        }
                        Text(
                            text = statusText,
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            color = if (envStatus == EnvStatus.RUNNING) TerminalMint else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Text(
                        text = "${strings.envRootfsPath}: $rootfsPath",
                        fontFamily = JetBrainsMonoFontFamily,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (envStatus == EnvStatus.RUNNING) {
                            OutlinedButton(
                                onClick = onStopEnv,
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("settings_stop_env_button")
                            ) {
                                Icon(Icons.Outlined.Stop, null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(strings.stop)
                            }
                        } else {
                            Button(
                                onClick = onStartEnv,
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("settings_start_env_button")
                            ) {
                                Icon(Icons.Outlined.PlayArrow, null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(strings.start)
                            }
                        }
                        OutlinedButton(
                            onClick = onRestartEnv,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("settings_restart_env_button")
                        ) {
                            Icon(Icons.Outlined.Refresh, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(strings.restart)
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    NavigationRowItem(
                        icon = { Icon(Icons.Outlined.Info, null, tint = TerminalAmber) },
                        title = strings.envLimitsTitle,
                        subtitle = strings.envLimitsDesc,
                        onClick = onOpenLimitations,
                        testTag = "settings_limits_row"
                    )
                    NavigationRowItem(
                        icon = { Icon(Icons.Outlined.RestartAlt, null, tint = MaterialTheme.colorScheme.error) },
                        title = strings.envReinstallTitle,
                        subtitle = strings.envReinstallDesc,
                        onClick = { onShowResetDialog(true) },
                        testTag = "settings_reset_row"
                    )
                }

                // Appearance Section
                SectionHeader(strings.secAppearance)
                SectionCard {
                    Text(strings.themeLabel, style = MaterialTheme.typography.titleMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = preferences.themeMode == ThemeMode.DARK,
                            onClick = { onThemeChange(ThemeMode.DARK) },
                            label = { Text(strings.themeDark) },
                            modifier = Modifier.testTag("settings_theme_dark")
                        )
                        FilterChip(
                            selected = preferences.themeMode == ThemeMode.LIGHT,
                            onClick = { onThemeChange(ThemeMode.LIGHT) },
                            label = { Text(strings.themeLight) },
                            modifier = Modifier.testTag("settings_theme_light")
                        )
                        FilterChip(
                            selected = preferences.themeMode == ThemeMode.SYSTEM,
                            onClick = { onThemeChange(ThemeMode.SYSTEM) },
                            label = { Text(strings.themeSystem) },
                            modifier = Modifier.testTag("settings_theme_system")
                        )
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    Text(strings.languageLabel, style = MaterialTheme.typography.titleMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = preferences.language == AppLanguage.SYSTEM,
                            onClick = { onLanguageChange(AppLanguage.SYSTEM) },
                            label = { Text(strings.langSystem) }
                        )
                        FilterChip(
                            selected = preferences.language == AppLanguage.DE,
                            onClick = { onLanguageChange(AppLanguage.DE) },
                            label = { Text(strings.langGerman) },
                            modifier = Modifier.testTag("settings_lang_de")
                        )
                        FilterChip(
                            selected = preferences.language == AppLanguage.EN,
                            onClick = { onLanguageChange(AppLanguage.EN) },
                            label = { Text(strings.langEnglish) },
                            modifier = Modifier.testTag("settings_lang_en")
                        )
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    Text(strings.schemeLabel, style = MaterialTheme.typography.titleMedium)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        TerminalSchemes.values.forEach { scheme ->
                            val selected = preferences.terminalScheme == scheme.id
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = scheme.background,
                                border = BorderStroke(
                                    width = if (selected) 2.dp else 1.dp,
                                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                                ),
                                modifier = Modifier
                                    .width(126.dp)
                                    .clickable { onSchemeChange(scheme.id) }
                                    .testTag("scheme_${scheme.id.key}")
                            ) {
                                Column(
                                    modifier = Modifier.padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                        Box(Modifier.size(10.dp).clip(CircleShape).background(scheme.promptUser))
                                        Box(Modifier.size(10.dp).clip(CircleShape).background(scheme.cursorColor))
                                        Box(Modifier.size(10.dp).clip(CircleShape).background(scheme.ansiBlue))
                                    }
                                    Text(
                                        text = if (strings.isGerman) scheme.labelDe else scheme.labelEn,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = scheme.foreground,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                    )
                                }
                            }
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(strings.fontSizeLabel, style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = "${preferences.fontSizeSp.roundToInt()} sp",
                            fontFamily = JetBrainsMonoFontFamily,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Slider(
                        value = preferences.fontSizeSp,
                        onValueChange = onFontSizeChange,
                        valueRange = 11f..22f,
                        steps = 10,
                        modifier = Modifier.testTag("settings_font_slider")
                    )

                    Text(strings.cursorStyleLabel, style = MaterialTheme.typography.titleMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = preferences.cursorStyle == CursorStyle.BLOCK,
                            onClick = { onCursorStyleChange(CursorStyle.BLOCK) },
                            label = { Text(strings.cursorBlock) }
                        )
                        FilterChip(
                            selected = preferences.cursorStyle == CursorStyle.UNDERLINE,
                            onClick = { onCursorStyleChange(CursorStyle.UNDERLINE) },
                            label = { Text(strings.cursorUnderline) }
                        )
                        FilterChip(
                            selected = preferences.cursorStyle == CursorStyle.BAR,
                            onClick = { onCursorStyleChange(CursorStyle.BAR) },
                            label = { Text(strings.cursorBar) }
                        )
                    }
                }

                // Terminal & Behavior Section
                SectionHeader(strings.secTerminal)
                SectionCard {
                    ToggleRow(
                        title = strings.extraKeysTitle,
                        subtitle = strings.extraKeysDesc,
                        checked = preferences.showExtraKeys,
                        onCheckedChange = onExtraKeysToggle,
                        testTag = "settings_extra_keys_switch"
                    )
                    ToggleRow(
                        title = strings.autoStartTitle,
                        subtitle = strings.autoStartDesc,
                        checked = preferences.autoStartEnv,
                        onCheckedChange = onAutoStartToggle
                    )
                    ToggleRow(
                        title = strings.backgroundTitle,
                        subtitle = strings.backgroundDesc,
                        checked = preferences.backgroundServiceEnabled,
                        onCheckedChange = { wantEnable ->
                            if (wantEnable && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                val granted = ContextCompat.checkSelfPermission(
                                    context,
                                    Manifest.permission.POST_NOTIFICATIONS
                                ) == PackageManager.PERMISSION_GRANTED
                                if (granted) onBackgroundServiceToggle(true)
                                else notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            } else {
                                onBackgroundServiceToggle(wantEnable)
                            }
                        },
                        testTag = "settings_background_switch"
                    )
                    ToggleRow(
                        title = strings.hapticsTitle,
                        subtitle = strings.hapticsDesc,
                        checked = preferences.hapticsEnabled,
                        onCheckedChange = onHapticsToggle
                    )
                }

                // Storage Consent Section
                SectionHeader(strings.secStorage)
                SectionCard {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(Icons.Outlined.FolderOpen, null, tint = MaterialTheme.colorScheme.primary)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = preferences.grantedStorageLabel ?: strings.notGranted,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = strings.storageConsentDesc,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        InfoBadge(
                            label = if (preferences.grantedStorageUri != null) strings.granted else strings.notGranted,
                            color = if (preferences.grantedStorageUri != null) TerminalMint.copy(alpha = 0.16f)
                            else MaterialTheme.colorScheme.surfaceContainerHigh,
                            contentColor = if (preferences.grantedStorageUri != null) TerminalMint
                            else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { folderLauncher.launch(null) },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("settings_pick_folder_button")
                        ) {
                            Text(strings.storagePickFolder)
                        }
                        if (preferences.grantedStorageUri != null) {
                            TextButton(
                                onClick = onRevokeStorage,
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Text(strings.revokeAccess, color = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }

                // Device Diagnostics
                if (deviceReport != null) {
                    SectionHeader(strings.secDiagnostics)
                    SectionCard {
                        KeyValueRow("Model", deviceReport.deviceModel, monoValue = false)
                        KeyValueRow(
                            "ABI",
                            if (deviceReport.isArm64) "${deviceReport.primaryAbi} (ARM64)" else deviceReport.primaryAbi
                        )
                        KeyValueRow("Android", "${deviceReport.androidVersion} (API ${deviceReport.sdkInt})")
                        KeyValueRow("CPU / RAM", "${deviceReport.cpuCores} cores / ${deviceReport.totalRamMb} MB")
                        KeyValueRow("Storage free", "${deviceReport.freeStorageMb} MB")
                        KeyValueRow("Rootfs size", "${deviceReport.rootfsSizeKb} KB")
                        KeyValueRow("PRoot bundled", if (deviceReport.prootBundled) "Yes" else "No (Prototype)")
                    }
                }

                // Imprint & Open-Source Licenses
                SectionHeader(strings.secAbout)
                SectionCard {
                    NavigationRowItem(
                        icon = { Icon(Icons.Outlined.Description, null, tint = MaterialTheme.colorScheme.primary) },
                        title = strings.licensesTitle,
                        subtitle = strings.licensesDesc,
                        onClick = onOpenLicenses,
                        testTag = "settings_licenses_row"
                    )
                    Text(
                        text = strings.imprintNote,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Spacer(Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun ToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = if (testTag != null) Modifier.testTag(testTag) else Modifier
        )
    }
}

@Composable
private fun NavigationRowItem(
    icon: @Composable () -> Unit,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 6.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        icon()
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Icon(
            Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
