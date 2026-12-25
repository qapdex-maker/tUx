package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.core.i18n.LocalAppStrings
import com.example.core.model.AppLanguage
import com.example.core.model.AppPreferences
import com.example.core.model.DeviceReport
import com.example.core.model.InstallProgress
import com.example.core.model.ThemeMode
import com.example.core.runtime.EnvironmentPaths
import com.example.ui.components.InfoBadge
import com.example.ui.components.KeyValueRow
import com.example.ui.components.SectionCard
import com.example.ui.components.TuxBrandEmblem
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.TerminalAmber
import com.example.ui.theme.TerminalMint

@Composable
fun SetupWizardScreen(
    deviceReport: DeviceReport?,
    preferences: AppPreferences,
    installProgress: InstallProgress,
    onLanguageChange: (AppLanguage) -> Unit,
    onThemeChange: (ThemeMode) -> Unit,
    onStorageSelected: (android.net.Uri?) -> Unit,
    onNotificationToggle: (Boolean) -> Unit,
    onStartInstall: (String) -> Unit,
    onOpenTerminal: () -> Unit
) {
    val strings = LocalAppStrings.current
    val context = LocalContext.current
    var currentStep by rememberSaveable { mutableIntStateOf(0) } // 0..4
    var limitsAcknowledged by rememberSaveable { mutableStateOf(false) }
    var username by rememberSaveable { mutableStateOf(preferences.linuxUsername) }
    var notifGranted by remember {
        mutableStateOf(
            Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS
                ) == PackageManager.PERMISSION_GRANTED
        )
    }

    val notifLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        notifGranted = granted
        onNotificationToggle(granted)
    }

    val folderPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) onStorageSelected(uri)
    }

    val usernameValid = remember(username) { EnvironmentPaths.isValidUsername(username) }
    val totalSteps = 5

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        containerColor = MaterialTheme.colorScheme.background
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.22f),
                            MaterialTheme.colorScheme.background,
                            MaterialTheme.colorScheme.background
                        )
                    )
                )
                .padding(padding),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 640.dp)
                    .padding(horizontal = 20.dp)
            ) {
                // Header
                Spacer(Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    InfoBadge(
                        label = "${strings.setupBadge} · ${strings.setupStepOf(currentStep + 1, totalSteps)}",
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                        contentColor = MaterialTheme.colorScheme.primary
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(
                            selected = preferences.language == AppLanguage.DE ||
                                (preferences.language == AppLanguage.SYSTEM && strings.isGerman),
                            onClick = { onLanguageChange(AppLanguage.DE) },
                            label = { Text("DE") },
                            modifier = Modifier.testTag("setup_lang_de")
                        )
                        FilterChip(
                            selected = preferences.language == AppLanguage.EN ||
                                (preferences.language == AppLanguage.SYSTEM && !strings.isGerman),
                            onClick = { onLanguageChange(AppLanguage.EN) },
                            label = { Text("EN") },
                            modifier = Modifier.testTag("setup_lang_en")
                        )
                    }
                }

                Spacer(Modifier.height(10.dp))
                LinearProgressIndicator(
                    progress = { (currentStep + 1f) / totalSteps.toFloat() },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(5.dp)
                        .clip(RoundedCornerShape(999.dp)),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.surfaceContainerHigh
                )

                Spacer(Modifier.height(16.dp))

                // Step content
                AnimatedContent(
                    targetState = currentStep,
                    modifier = Modifier.weight(1f),
                    transitionSpec = { fadeIn() togetherWith fadeOut() },
                    label = "setup_step"
                ) { step ->
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        when (step) {
                            0 -> WelcomeAndCheckStep(deviceReport)
                            1 -> LimitsStep(
                                acknowledged = limitsAcknowledged,
                                onToggleAcknowledge = { limitsAcknowledged = it }
                            )
                            2 -> UserProfileStep(
                                username = username,
                                isValid = usernameValid,
                                onUsernameChange = { username = it.lowercase() },
                                themeMode = preferences.themeMode,
                                onThemeChange = onThemeChange
                            )
                            3 -> PermissionsStep(
                                notifGranted = notifGranted,
                                storageLabel = preferences.grantedStorageLabel,
                                onRequestNotif = {
                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                        notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                    } else {
                                        notifGranted = true
                                        onNotificationToggle(true)
                                    }
                                },
                                onPickFolder = { folderPickerLauncher.launch(null) }
                            )
                            4 -> InstallStep(
                                username = username,
                                installProgress = installProgress,
                                onStartInstall = { onStartInstall(username) }
                            )
                        }
                        Spacer(Modifier.height(12.dp))
                    }
                }

                // Bottom navigation bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(vertical = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (currentStep > 0 && !installProgress.isRunning && !installProgress.isComplete) {
                        OutlinedButton(
                            onClick = { currentStep-- },
                            modifier = Modifier
                                .heightIn(min = 50.dp)
                                .testTag("setup_back_button")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text(strings.back)
                        }
                    }

                    Spacer(Modifier.weight(1f))

                    when (currentStep) {
                        4 -> {
                            if (installProgress.isComplete) {
                                Button(
                                    onClick = onOpenTerminal,
                                    modifier = Modifier
                                        .heightIn(min = 52.dp)
                                        .testTag("setup_open_shell_button"),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.primary
                                    )
                                ) {
                                    Icon(Icons.Outlined.Terminal, contentDescription = null)
                                    Spacer(Modifier.width(8.dp))
                                    Text(strings.setupOpenShell)
                                }
                            } else {
                                Button(
                                    onClick = { onStartInstall(username) },
                                    enabled = !installProgress.isRunning,
                                    modifier = Modifier
                                        .heightIn(min = 52.dp)
                                        .testTag("setup_install_button")
                                ) {
                                    if (installProgress.isRunning) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(18.dp),
                                            strokeWidth = 2.dp,
                                            color = MaterialTheme.colorScheme.onPrimary
                                        )
                                        Spacer(Modifier.width(10.dp))
                                        Text(strings.setupInstallingLabel)
                                    } else {
                                        Text(
                                            if (installProgress.errorMessage != null) strings.retry
                                            else strings.setupInstallButton
                                        )
                                    }
                                }
                            }
                        }

                        else -> {
                            val canProceed = when (currentStep) {
                                1 -> limitsAcknowledged
                                2 -> usernameValid
                                else -> true
                            }
                            Button(
                                onClick = { currentStep++ },
                                enabled = canProceed,
                                modifier = Modifier
                                    .heightIn(min = 52.dp)
                                    .testTag("setup_next_button")
                            ) {
                                Text(strings.continueLabel)
                                Spacer(Modifier.width(8.dp))
                                Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WelcomeAndCheckStep(report: DeviceReport?) {
    val strings = LocalAppStrings.current

    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            TuxBrandEmblem(size = 64.dp)
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = strings.setupWelcomeTitle,
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "Ubuntu 24.04.2 LTS · Rootless",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }

        Text(
            text = strings.setupWelcomeSubtitle,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        SectionCard {
            Text(
                text = strings.setupDeviceCheckTitle,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            if (report != null) {
                KeyValueRow(
                    label = "ABI",
                    value = if (report.isArm64) "${report.primaryAbi} ✓" else report.primaryAbi,
                    valueColor = if (report.isArm64) TerminalMint else TerminalAmber
                )
                Text(
                    text = if (report.isArm64) strings.setupArm64Ok else strings.setupNonArm64Warn,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (report.isArm64) TerminalMint else TerminalAmber
                )
                KeyValueRow(
                    label = strings.setupAndroidLabel,
                    value = "Android ${report.androidVersion} (API ${report.sdkInt})"
                )
                KeyValueRow(
                    label = strings.setupCpuRamLabel,
                    value = "${report.cpuCores} cores · ${report.totalRamMb} MB"
                )
                KeyValueRow(
                    label = strings.setupStorageFree,
                    value = "${report.freeStorageMb} MB / ${report.totalStorageMb} MB"
                )
                KeyValueRow(
                    label = strings.setupShellCheck,
                    value = if (report.nativeShAvailable) "OK" else "Missing",
                    valueColor = if (report.nativeShAvailable) TerminalMint else MaterialTheme.colorScheme.error
                )
            }
        }

        InfoBadge(
            label = strings.setupNoRootNote,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            contentColor = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun LimitsStep(
    acknowledged: Boolean,
    onToggleAcknowledge: (Boolean) -> Unit
) {
    val strings = LocalAppStrings.current
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            text = strings.setupLimitsTitle,
            style = MaterialTheme.typography.headlineMedium
        )
        Text(
            text = strings.setupLimitsSubtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        LimitationsListBody()
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .clickable { onToggleAcknowledge(!acknowledged) }
                .testTag("setup_ack_limits_checkbox"),
            color = MaterialTheme.colorScheme.surfaceContainer,
            border = BorderStroke(
                1.dp,
                if (acknowledged) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
            )
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Checkbox(
                    checked = acknowledged,
                    onCheckedChange = onToggleAcknowledge
                )
                Text(
                    text = strings.setupLimitsAcknowledge,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.padding(end = 12.dp)
                )
            }
        }
    }
}

@Composable
private fun UserProfileStep(
    username: String,
    isValid: Boolean,
    onUsernameChange: (String) -> Unit,
    themeMode: ThemeMode,
    onThemeChange: (ThemeMode) -> Unit
) {
    val strings = LocalAppStrings.current
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text(
            text = strings.setupUserTitle,
            style = MaterialTheme.typography.headlineMedium
        )
        Text(
            text = strings.setupUserSubtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        SectionCard {
            OutlinedTextField(
                value = username,
                onValueChange = onUsernameChange,
                label = { Text(strings.setupUsernameLabel) },
                leadingIcon = { Icon(Icons.Outlined.Person, contentDescription = null) },
                supportingText = {
                    Text(if (isValid) strings.setupUsernameHint else strings.setupUsernameError)
                },
                isError = !isValid,
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.None,
                    imeAction = ImeAction.Done
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("setup_username_input")
            )
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "${username.ifBlank { "ubuntu" }}@tux-ubuntu:~$ _",
                    fontFamily = JetBrainsMonoFontFamily,
                    style = MaterialTheme.typography.bodyMedium,
                    color = TerminalMint,
                    modifier = Modifier.padding(12.dp)
                )
            }
        }

        SectionCard {
            Text(
                text = strings.themeLabel,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = themeMode == ThemeMode.DARK,
                    onClick = { onThemeChange(ThemeMode.DARK) },
                    label = { Text(strings.themeDark) },
                    modifier = Modifier.testTag("setup_theme_dark")
                )
                FilterChip(
                    selected = themeMode == ThemeMode.LIGHT,
                    onClick = { onThemeChange(ThemeMode.LIGHT) },
                    label = { Text(strings.themeLight) },
                    modifier = Modifier.testTag("setup_theme_light")
                )
                FilterChip(
                    selected = themeMode == ThemeMode.SYSTEM,
                    onClick = { onThemeChange(ThemeMode.SYSTEM) },
                    label = { Text(strings.themeSystem) },
                    modifier = Modifier.testTag("setup_theme_system")
                )
            }
        }
    }
}

@Composable
private fun PermissionsStep(
    notifGranted: Boolean,
    storageLabel: String?,
    onRequestNotif: () -> Unit,
    onPickFolder: () -> Unit
) {
    val strings = LocalAppStrings.current
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text(
            text = strings.setupPermissionsTitle,
            style = MaterialTheme.typography.headlineMedium
        )
        Text(
            text = strings.setupPermissionsSubtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        SectionCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.Top
            ) {
                Icon(
                    imageVector = Icons.Outlined.NotificationsActive,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(strings.setupNotifTitle, style = MaterialTheme.typography.titleMedium)
                    Text(
                        strings.setupNotifDesc,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(4.dp))
                    if (notifGranted) {
                        InfoBadge(
                            label = "✓ ${strings.granted}",
                            color = TerminalMint.copy(alpha = 0.16f),
                            contentColor = TerminalMint
                        )
                    } else {
                        OutlinedButton(
                            onClick = onRequestNotif,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("setup_notif_button")
                        ) {
                            Text(strings.setupNotifButton)
                        }
                    }
                }
            }
        }

        SectionCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.Top
            ) {
                Icon(
                    imageVector = Icons.Outlined.FolderOpen,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(strings.setupStorageTitle, style = MaterialTheme.typography.titleMedium)
                    Text(
                        strings.setupStorageDesc,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(4.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(
                            onClick = onPickFolder,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("setup_storage_button")
                        ) {
                            Text(strings.setupStorageButton)
                        }
                        if (!storageLabel.isNullOrBlank()) {
                            InfoBadge(
                                label = "✓ $storageLabel",
                                color = TerminalMint.copy(alpha = 0.16f),
                                contentColor = TerminalMint
                            )
                        }
                    }
                }
            }
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 4.dp)
        ) {
            Icon(
                Icons.Outlined.Shield,
                contentDescription = null,
                tint = TerminalMint,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = strings.setupNoRootNote,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun InstallStep(
    username: String,
    installProgress: InstallProgress,
    onStartInstall: () -> Unit
) {
    val strings = LocalAppStrings.current
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text(
            text = if (installProgress.isComplete) strings.setupReadyTitle else strings.setupInstallTitle,
            style = MaterialTheme.typography.headlineMedium
        )
        Text(
            text = if (installProgress.isComplete) strings.setupReadySubtitle else strings.setupInstallSubtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        SectionCard {
            KeyValueRow(label = "Distribution", value = "Ubuntu 24.04.2 LTS")
            KeyValueRow(label = strings.setupUsernameLabel, value = username.ifBlank { "ubuntu" })
            KeyValueRow(label = "Root required", value = "No (Sandbox)")
            if (installProgress.isRunning || installProgress.isComplete) {
                Spacer(Modifier.height(4.dp))
                LinearProgressIndicator(
                    progress = { installProgress.progress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(999.dp)),
                    color = if (installProgress.isComplete) TerminalMint else MaterialTheme.colorScheme.primary
                )
            }
        }

        if (installProgress.logLines.isNotEmpty()) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    installProgress.logLines.forEach { line ->
                        Text(
                            text = line,
                            fontFamily = JetBrainsMonoFontFamily,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (installProgress.isComplete && line == installProgress.logLines.last()) {
                                TerminalMint
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            }
                        )
                    }
                }
            }
        }

        if (installProgress.isComplete) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(Icons.Outlined.CheckCircle, contentDescription = null, tint = TerminalMint)
                Text(
                    text = "$username@tux-ubuntu:~",
                    fontFamily = JetBrainsMonoFontFamily,
                    color = TerminalMint,
                    style = MaterialTheme.typography.titleMedium
                )
            }
        }

        if (installProgress.errorMessage != null) {
            Text(
                text = installProgress.errorMessage,
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodyMedium
            )
        }
    }
}
