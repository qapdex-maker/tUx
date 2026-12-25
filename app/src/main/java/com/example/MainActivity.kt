package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.core.i18n.LocalAppStrings
import com.example.core.i18n.resolveStrings
import com.example.core.model.AppScreen
import com.example.ui.screens.LicensesScreen
import com.example.ui.screens.LimitationsScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SetupWizardScreen
import com.example.ui.screens.TerminalScreen
import com.example.ui.theme.TuxTheme
import com.example.ui.viewmodel.TuxViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val viewModel: TuxViewModel = viewModel()
            val state by viewModel.uiState.collectAsStateWithLifecycle()
            val strings = resolveStrings(state.preferences.language)

            CompositionLocalProvider(LocalAppStrings provides strings) {
                TuxTheme(themeMode = state.preferences.themeMode) {
                    if (!state.isLoaded) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(MaterialTheme.colorScheme.background),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                        }
                    } else {
                        Crossfade(targetState = state.currentScreen, label = "tux_screen") { screen ->
                            when (screen) {
                                AppScreen.SETUP -> SetupWizardScreen(
                                    deviceReport = state.deviceReport,
                                    preferences = state.preferences,
                                    installProgress = state.installProgress,
                                    onLanguageChange = viewModel::setLanguage,
                                    onThemeChange = viewModel::setThemeMode,
                                    onStorageSelected = viewModel::onStorageFolderSelected,
                                    onNotificationToggle = viewModel::setBackgroundServiceEnabled,
                                    onStartInstall = viewModel::startInstallation,
                                    onOpenTerminal = viewModel::finishSetupAndOpenTerminal
                                )

                                AppScreen.TERMINAL -> TerminalScreen(
                                    preferences = state.preferences,
                                    envStatus = state.envStatus,
                                    sessions = state.sessions,
                                    activeSession = state.activeSession,
                                    toastMessage = state.lastToastMessage,
                                    onShowToast = viewModel::showToast,
                                    onClearToast = viewModel::clearToast,
                                    onExecuteCommand = viewModel::executeCommand,
                                    onInterruptCommand = viewModel::interruptActiveCommand,
                                    onClearScreen = viewModel::clearActiveSession,
                                    onNewTab = { viewModel.createNewSession() },
                                    onSelectTab = viewModel::selectSession,
                                    onCloseTab = viewModel::closeSession,
                                    onStartEnv = viewModel::startEnvironment,
                                    onStopEnv = viewModel::stopEnvironment,
                                    onRestartEnv = viewModel::restartEnvironment,
                                    onFontSizeChange = viewModel::setFontSize,
                                    onOpenSettings = { viewModel.navigateTo(AppScreen.SETTINGS) },
                                    onOpenLimitations = { viewModel.navigateTo(AppScreen.LIMITATIONS) }
                                )

                                AppScreen.SETTINGS -> SettingsScreen(
                                    preferences = state.preferences,
                                    envStatus = state.envStatus,
                                    deviceReport = state.deviceReport,
                                    rootfsPath = state.rootfsPathDisplay,
                                    showResetDialog = state.showResetConfirmDialog,
                                    onBack = { viewModel.navigateBack() },
                                    onStartEnv = viewModel::startEnvironment,
                                    onStopEnv = viewModel::stopEnvironment,
                                    onRestartEnv = viewModel::restartEnvironment,
                                    onShowResetDialog = viewModel::setResetDialogVisible,
                                    onConfirmReset = viewModel::confirmResetAndReinstall,
                                    onOpenLimitations = { viewModel.navigateTo(AppScreen.LIMITATIONS) },
                                    onOpenLicenses = { viewModel.navigateTo(AppScreen.LICENSES) },
                                    onThemeChange = viewModel::setThemeMode,
                                    onLanguageChange = viewModel::setLanguage,
                                    onSchemeChange = viewModel::setTerminalScheme,
                                    onFontSizeChange = viewModel::setFontSize,
                                    onCursorStyleChange = viewModel::setCursorStyle,
                                    onExtraKeysToggle = viewModel::setShowExtraKeys,
                                    onAutoStartToggle = viewModel::setAutoStartEnv,
                                    onBackgroundServiceToggle = viewModel::setBackgroundServiceEnabled,
                                    onHapticsToggle = viewModel::setHapticsEnabled,
                                    onStorageSelected = viewModel::onStorageFolderSelected,
                                    onRevokeStorage = viewModel::revokeStorageFolder
                                )

                                AppScreen.LIMITATIONS -> LimitationsScreen(
                                    onBack = { viewModel.navigateBack() }
                                )

                                AppScreen.LICENSES -> LicensesScreen(
                                    onBack = { viewModel.navigateBack() }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
