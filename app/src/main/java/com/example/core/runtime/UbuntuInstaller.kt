package com.example.core.runtime

import android.os.Build
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File

/**
 * Bootstraps, verifies, and resets the isolated Ubuntu 24.04 LTS rootfs
 * directory skeleton inside app-private storage (no root required).
 */
class UbuntuInstaller(
    private val paths: EnvironmentPaths
) {
    data class StepEvent(
        val stepIndex: Int,
        val progress: Float,
        val message: String
    )

    suspend fun install(
        rawUsername: String,
        isGerman: Boolean,
        onProgress: (StepEvent) -> Unit
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val username = EnvironmentPaths.sanitizeUsername(rawUsername)
            val homeDir = paths.homeDirFor(username)

            onProgress(
                StepEvent(
                    1, 0.18f,
                    if (isGerman) "[1/5] Prüfe isolierten Speicherpfad: ${paths.rootfsDir.name}/"
                    else "[1/5] Checking isolated storage path: ${paths.rootfsDir.name}/"
                )
            )
            val dirs = listOf(
                paths.baseDir,
                paths.rootfsDir,
                paths.etcDir,
                paths.tuxMetaDir,
                paths.homeRootDir,
                homeDir,
                File(homeDir, "projects"),
                File(homeDir, ".config"),
                paths.tmpDir,
                paths.aptDir,
                paths.usrBinDir,
                paths.sharedMountDir,
                File(paths.rootfsDir, "var/log"),
                File(paths.rootfsDir, "root")
            )
            dirs.forEach { dir ->
                if (!dir.exists() && !dir.mkdirs()) {
                    throw IllegalStateException("Cannot create directory: ${dir.absolutePath}")
                }
            }
            delay(180)

            onProgress(
                StepEvent(
                    2, 0.38f,
                    if (isGerman) "[2/5] Erstelle Ubuntu 24.04 LTS Basis-Metadaten (os-release, hostname)..."
                    else "[2/5] Writing Ubuntu 24.04 LTS base metadata (os-release, hostname)..."
                )
            )
            File(paths.etcDir, "os-release").writeText(
                """
                PRETTY_NAME="Ubuntu 24.04.2 LTS (tUx Sandbox Profile)"
                NAME="Ubuntu"
                VERSION_ID="24.04"
                VERSION="24.04.2 LTS (Noble Numbat)"
                VERSION_CODENAME=noble
                ID=ubuntu
                ID_LIKE=debian
                HOME_URL="https://www.ubuntu.com/"
                TUX_MODE="android-sandbox-prototype"
                """.trimIndent() + "\n"
            )
            File(paths.etcDir, "hostname").writeText("tux-ubuntu\n")
            File(paths.etcDir, "hosts").writeText(
                """
                127.0.0.1 localhost
                127.0.1.1 tux-ubuntu
                ::1       localhost ip6-localhost ip6-loopback
                """.trimIndent() + "\n"
            )
            File(paths.etcDir, "passwd").writeText(
                """
                root:x:0:0:root:/root:/bin/bash
                $username:x:1000:1000:$username:/home/$username:/bin/bash
                """.trimIndent() + "\n"
            )
            delay(200)

            onProgress(
                StepEvent(
                    3, 0.60f,
                    if (isGerman) "[3/5] Konfiguriere Benutzer '$username' und Home-Verzeichnis..."
                    else "[3/5] Configuring user '$username' and home directory..."
                )
            )
            File(homeDir, ".bashrc").writeText(
                """
                # tUx Ubuntu LTS Shell Profile
                export USER="$username"
                export HOSTNAME="tux-ubuntu"
                export LANG="${if (isGerman) "de_DE.UTF-8" else "en_US.UTF-8"}"
                export TERM="xterm-256color"
                alias ll='ls -la'
                alias la='ls -a'
                """.trimIndent() + "\n"
            )
            File(homeDir, ".profile").writeText(
                """
                # Loaded for login shells in tUx
                if [ -f "${'$'}HOME/.bashrc" ]; then
                  . "${'$'}HOME/.bashrc"
                fi
                """.trimIndent() + "\n"
            )
            File(homeDir, "README_tUx.txt").writeText(
                if (isGerman) {
                    """
                    Willkommen bei tUx (Prototyp)!
                    ================================
                    Diese Umgebung ist ein isoliertes Ubuntu-24.04-LTS-Dateisystemprofil
                    innerhalb des privaten Android-App-Speichers (ohne Root-Rechte).

                    Wichtige Hinweise:
                    - Befehle werden aktuell über die echte Android-Sandbox-Shell (/system/bin/sh)
                      ausgeführt.
                    - Ein gebündeltes ARM64-PRoot-/Ubuntu-rootfs-Binary ist in diesem Prototyp
                      noch nicht enthalten (siehe 'tux-limits').
                    - Tipp: Gib 'help', 'tux-info' oder 'tux-limits' ein.
                    """.trimIndent() + "\n"
                } else {
                    """
                    Welcome to tUx (Prototype)!
                    ===========================
                    This environment provides an isolated Ubuntu 24.04 LTS filesystem profile
                    inside Android's private app storage (no root required).

                    Important notes:
                    - Commands currently execute via Android's real sandboxed shell (/system/bin/sh).
                    - A bundled ARM64 PRoot/Ubuntu rootfs binary is not yet included in this
                      standalone prototype (run 'tux-limits' for details).
                    - Tip: Type 'help', 'tux-info', or 'tux-limits'.
                    """.trimIndent() + "\n"
                }
            )
            delay(200)

            onProgress(
                StepEvent(
                    4, 0.82f,
                    if (isGerman) "[4/5] Schreibe Kompatibilitäts- und Einschränkungsbericht..."
                    else "[4/5] Writing compatibility and limitation manifest..."
                )
            )
            val abi = Build.SUPPORTED_ABIS.firstOrNull() ?: "unknown"
            File(paths.tuxMetaDir, "limitations.txt").writeText(
                """
                tUx Runtime Status
                Primary ABI: $abi
                Android SDK: ${Build.VERSION.SDK_INT} (${Build.VERSION.RELEASE})
                Execution Engine: /system/bin/sh (Android Sandbox) + Ubuntu LTS Profile Metadata
                PRoot Bundled: false
                Real APT Available: false (requires bundled ARM64 glibc rootfs + PRoot)
                Root Required: false
                """.trimIndent() + "\n"
            )
            delay(180)

            onProgress(
                StepEvent(
                    5, 1.0f,
                    if (isGerman) "[5/5] Abschluss: Ubuntu-LTS-Profil bereit für '$username'."
                    else "[5/5] Finalizing: Ubuntu LTS profile ready for '$username'."
                )
            )
            val marker = JSONObject().apply {
                put("distro", "Ubuntu 24.04.2 LTS")
                put("codename", "noble")
                put("username", username)
                put("abi", abi)
                put("installedAt", System.currentTimeMillis())
                put("mode", "sandbox-prototype")
            }
            paths.markerFile.writeText(marker.toString(2))
            username
        }
    }

    suspend fun resetAndDeleteAll(): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            if (paths.rootfsDir.exists()) {
                paths.rootfsDir.deleteRecursively()
            }
        }
    }
}
