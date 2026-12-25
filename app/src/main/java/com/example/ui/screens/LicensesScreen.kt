package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.i18n.LocalAppStrings
import com.example.ui.components.InfoBadge
import com.example.ui.components.SectionCard
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.TerminalAmber
import com.example.ui.theme.TerminalMint

private data class LicenseItem(
    val name: String,
    val url: String,
    val licenseBadge: String,
    val isCaution: Boolean,
    val noteDe: String,
    val noteEn: String
)

private val OpenSourceLicenses = listOf(
    LicenseItem(
        name = "Termux (termux/termux-app)",
        url = "https://github.com/termux/termux-app",
        licenseBadge = "GPLv3 / Apache 2.0 / MIT",
        isCaution = true,
        noteDe = "Hauptprojekt unter GPLv3 only; terminal-view und terminal-emulator unter Apache 2.0; termux-shared unter MIT. tUx orientiert sich funktional an Termux, übernimmt in diesem Prototyp jedoch keinen GPLv3-Quellcode direkt.",
        noteEn = "Main repository under GPLv3 only; terminal-view and terminal-emulator under Apache 2.0; termux-shared under MIT. tUx takes functional inspiration from Termux without directly copying GPLv3 source code in this prototype."
    ),
    LicenseItem(
        name = "Termux-Ubuntu-LTS (qapdex-maker)",
        url = "https://github.com/qapdex-maker/Termux-Ubuntu-LTS",
        licenseBadge = "Prüfung erforderlich",
        isCaution = true,
        noteDe = "Referenz für das Ubuntu-24.04-LTS-Profil (PRoot). Es wurde öffentlich keine eindeutige SPDX-Lizenz indexiert — vor einer Weiterverbreitung muss die LICENSE-Datei direkt im Repository geprüft bzw. bestätigt werden.",
        noteEn = "Reference for the Ubuntu 24.04 LTS (PRoot) guest profile. No explicit SPDX license is publicly indexed — verify the LICENSE file directly in the repository root before redistribution."
    ),
    LicenseItem(
        name = "Jetpack Compose, Material 3 & AndroidX DataStore",
        url = "https://developer.android.com/jetpack",
        licenseBadge = "Apache 2.0",
        isCaution = false,
        noteDe = "Offizielle Android-Bibliotheken für Benutzeroberfläche, Barrierefreiheit und lokale Einstellungen.",
        noteEn = "Official Android libraries for UI rendering, accessibility, and local preferences persistence."
    ),
    LicenseItem(
        name = "Kotlin Coroutines",
        url = "https://github.com/Kotlin/kotlinx.coroutines",
        licenseBadge = "Apache 2.0",
        isCaution = false,
        noteDe = "Asynchrone Prozessausführung und Stream-Verarbeitung.",
        noteEn = "Asynchronous shell execution and stream handling."
    ),
    LicenseItem(
        name = "JetBrains Mono, Inter & Space Grotesk",
        url = "https://fonts.google.com/",
        licenseBadge = "SIL OFL 1.1",
        isCaution = false,
        noteDe = "Lokal gebündelte Schriftarten für maximale Lesbarkeit im Terminal und in der Oberfläche.",
        noteEn = "Locally bundled fonts for crisp readability across the terminal and UI."
    ),
    LicenseItem(
        name = "Ubuntu (Markenhinweis)",
        url = "https://ubuntu.com/legal/intellectual-property-policy",
        licenseBadge = "Trademark",
        isCaution = false,
        noteDe = "Ubuntu ist eine eingetragene Marke von Canonical Ltd. Dieses Projekt steht in keiner offiziellen Verbindung zu Canonical.",
        noteEn = "Ubuntu is a registered trademark of Canonical Ltd. This project is not affiliated with or endorsed by Canonical."
    )
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LicensesScreen(
    onBack: () -> Unit
) {
    val strings = LocalAppStrings.current
    BackHandler(onBack = onBack)

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Text(strings.licensesTitle, style = MaterialTheme.typography.titleLarge)
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("licenses_back_button")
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
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = strings.imprintNote,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                OpenSourceLicenses.forEach { item ->
                    SectionCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = item.name,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(Modifier.width(8.dp))
                            InfoBadge(
                                label = item.licenseBadge,
                                color = if (item.isCaution) TerminalAmber.copy(alpha = 0.16f)
                                else TerminalMint.copy(alpha = 0.16f),
                                contentColor = if (item.isCaution) TerminalAmber else TerminalMint
                            )
                        }
                        Text(
                            text = item.url,
                            fontFamily = JetBrainsMonoFontFamily,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = if (strings.isGerman) item.noteDe else item.noteEn,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }
}
