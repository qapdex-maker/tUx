package com.example.core.runtime

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import com.example.core.model.LineType
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.File
import java.io.InputStreamReader
import java.util.concurrent.ConcurrentHashMap

/**
 * Executes real shell commands inside Android's sandboxed `/system/bin/sh`
 * rooted at the isolated tUx Ubuntu LTS directory layout.
 *
 * Commands specific to the Ubuntu LTS prototype (such as `apt`, `lsb_release`,
 * `tux-info`, `tux-limits`, `tux-storage`) provide honest, real diagnostic
 * output without fabricating package installations or root privileges.
 */
class ShellEngine(
    private val context: Context,
    private val paths: EnvironmentPaths,
    private val deviceInspector: DeviceInspector
) {
    data class OutputChunk(
        val text: String,
        val type: LineType
    )

    data class ExecutionResult(
        val newWorkingDir: String,
        val exitCode: Int,
        val clearScreen: Boolean = false,
        val requestExit: Boolean = false,
        val requestLimitsScreen: Boolean = false
    )

    private val runningProcesses = ConcurrentHashMap<String, Process>()

    fun cancelSession(sessionId: String): Boolean {
        val process = runningProcesses.remove(sessionId) ?: return false
        return try {
            process.destroy()
            true
        } catch (_: Exception) {
            false
        }
    }

    fun cancelAll() {
        runningProcesses.keys.toList().forEach { cancelSession(it) }
    }

    suspend fun executeCommand(
        sessionId: String,
        rawCommand: String,
        currentDirPath: String,
        username: String,
        isGerman: Boolean,
        grantedStorageUri: String?,
        onOutput: suspend (OutputChunk) -> Unit
    ): ExecutionResult = withContext(Dispatchers.IO) {
        val trimmed = rawCommand.trim()
        val homeDir = paths.homeDirFor(username).also { if (!it.exists()) it.mkdirs() }
        val workingDir = File(currentDirPath).takeIf { it.exists() && it.isDirectory } ?: homeDir

        if (trimmed.isEmpty()) {
            return@withContext ExecutionResult(workingDir.absolutePath, 0)
        }

        val parts = splitCommand(trimmed)
        val cmd = parts.firstOrNull()?.lowercase() ?: ""
        val args = if (parts.size > 1) parts.drop(1) else emptyList()

        when (cmd) {
            "clear", "cls" -> return@withContext ExecutionResult(
                newWorkingDir = workingDir.absolutePath,
                exitCode = 0,
                clearScreen = true
            )

            "exit", "logout" -> return@withContext ExecutionResult(
                newWorkingDir = workingDir.absolutePath,
                exitCode = 0,
                requestExit = true
            )

            "help", "tux-help" -> {
                onOutput(OutputChunk(buildHelpText(isGerman), LineType.STDOUT))
                return@withContext ExecutionResult(workingDir.absolutePath, 0)
            }

            "tux-limits" -> {
                onOutput(OutputChunk(buildLimitsText(isGerman), LineType.SYSTEM))
                return@withContext ExecutionResult(
                    newWorkingDir = workingDir.absolutePath,
                    exitCode = 0,
                    requestLimitsScreen = false
                )
            }

            "tux-info", "neofetch" -> {
                onOutput(OutputChunk(buildInfoText(username, isGerman), LineType.STDOUT))
                return@withContext ExecutionResult(workingDir.absolutePath, 0)
            }

            "tux-storage" -> {
                onOutput(OutputChunk(inspectGrantedStorage(grantedStorageUri, isGerman), LineType.STDOUT))
                return@withContext ExecutionResult(workingDir.absolutePath, 0)
            }

            "whoami" -> {
                onOutput(OutputChunk(username, LineType.STDOUT))
                return@withContext ExecutionResult(workingDir.absolutePath, 0)
            }

            "hostname" -> {
                onOutput(OutputChunk("tux-ubuntu", LineType.STDOUT))
                return@withContext ExecutionResult(workingDir.absolutePath, 0)
            }

            "lsb_release" -> {
                onOutput(
                    OutputChunk(
                        """
                        No LSB modules are available.
                        Distributor ID: Ubuntu
                        Description:    Ubuntu 24.04.2 LTS (tUx Sandbox Profile)
                        Release:        24.04
                        Codename:       noble
                        """.trimIndent(),
                        LineType.STDOUT
                    )
                )
                return@withContext ExecutionResult(workingDir.absolutePath, 0)
            }

            "apt", "apt-get" -> {
                onOutput(OutputChunk(buildAptConstraintMessage(args, isGerman), LineType.STDERR))
                return@withContext ExecutionResult(workingDir.absolutePath, 1)
            }

            "sudo", "su" -> {
                val msg = if (isGerman) {
                    "\u001B[33m[tUx]\u001B[0m '$cmd' ist nicht verfügbar: tUx läuft ohne Root-Rechte in der Android-Sandbox."
                } else {
                    "\u001B[33m[tUx]\u001B[0m '$cmd' is unavailable: tUx runs rootless inside the Android sandbox."
                }
                onOutput(OutputChunk(msg, LineType.STDERR))
                return@withContext ExecutionResult(workingDir.absolutePath, 1)
            }

            "cd" -> {
                val targetArg = args.firstOrNull() ?: "~"
                val resolved = resolveTargetDir(targetArg, workingDir, homeDir)
                return@withContext if (resolved.exists() && resolved.isDirectory) {
                    ExecutionResult(resolved.absolutePath, 0)
                } else {
                    val err = if (isGerman) {
                        "bash: cd: $targetArg: Datei oder Verzeichnis nicht gefunden"
                    } else {
                        "bash: cd: $targetArg: No such file or directory"
                    }
                    onOutput(OutputChunk(err, LineType.STDERR))
                    ExecutionResult(workingDir.absolutePath, 1)
                }
            }

            "pwd" -> {
                onOutput(OutputChunk(paths.displayPath(workingDir.absolutePath, username), LineType.STDOUT))
                return@withContext ExecutionResult(workingDir.absolutePath, 0)
            }
        }

        // Execute real command via Android's native sandboxed /system/bin/sh
        executeRealShell(
            sessionId = sessionId,
            command = trimmed,
            workingDir = workingDir,
            username = username,
            isGerman = isGerman,
            onOutput = onOutput
        )
    }

    private suspend fun executeRealShell(
        sessionId: String,
        command: String,
        workingDir: File,
        username: String,
        isGerman: Boolean,
        onOutput: suspend (OutputChunk) -> Unit
    ): ExecutionResult {
        val shBinary = File("/system/bin/sh")
        if (!shBinary.exists() || !shBinary.canExecute()) {
            val msg = if (isGerman) {
                "Fehler: /system/bin/sh ist auf diesem Gerät nicht ausführbar."
            } else {
                "Error: /system/bin/sh is not executable on this device."
            }
            onOutput(OutputChunk(msg, LineType.STDERR))
            return ExecutionResult(workingDir.absolutePath, 127)
        }

        var process: Process? = null
        return try {
            val pb = ProcessBuilder(shBinary.absolutePath, "-c", command)
                .directory(workingDir)
                .redirectErrorStream(false)

            val env = pb.environment()
            env["HOME"] = paths.homeDirFor(username).absolutePath
            env["USER"] = username
            env["LOGNAME"] = username
            env["HOSTNAME"] = "tux-ubuntu"
            env["UBUNTU_ROOT"] = paths.rootfsDir.absolutePath
            env["TMPDIR"] = paths.tmpDir.absolutePath
            env["TERM"] = "xterm-256color"
            env["LANG"] = if (isGerman) "de_DE.UTF-8" else "en_US.UTF-8"

            process = pb.start()
            runningProcesses[sessionId] = process

            val stdoutReader = BufferedReader(InputStreamReader(process.inputStream))
            val stderrReader = BufferedReader(InputStreamReader(process.errorStream))

            // Read stdout lines as they arrive
            var line: String?
            while (stdoutReader.readLine().also { line = it } != null) {
                onOutput(OutputChunk(line!!, LineType.STDOUT))
            }
            while (stderrReader.readLine().also { line = it } != null) {
                onOutput(OutputChunk(line!!, LineType.STDERR))
            }

            val code = process.waitFor()
            ExecutionResult(workingDir.absolutePath, code)
        } catch (ce: CancellationException) {
            process?.destroy()
            val msg = if (isGerman) "^C (Prozess unterbrochen)" else "^C (Process interrupted)"
            onOutput(OutputChunk(msg, LineType.SYSTEM))
            throw ce
        } catch (e: Exception) {
            val errMsg = if (isGerman) {
                "Ausführungsfehler: ${e.message ?: e::class.java.simpleName}"
            } else {
                "Execution error: ${e.message ?: e::class.java.simpleName}"
            }
            onOutput(OutputChunk(errMsg, LineType.STDERR))
            ExecutionResult(workingDir.absolutePath, 1)
        } finally {
            runningProcesses.remove(sessionId)
            try {
                process?.inputStream?.close()
                process?.errorStream?.close()
                process?.outputStream?.close()
            } catch (_: Exception) {
            }
        }
    }

    private fun resolveTargetDir(arg: String, current: File, home: File): File {
        val candidate = when {
            arg == "~" || arg == "\$HOME" -> home
            arg.startsWith("~/") -> File(home, arg.removePrefix("~/"))
            arg == "/" -> paths.rootfsDir
            arg.startsWith("/") -> {
                val insideRoot = File(paths.rootfsDir, arg.removePrefix("/"))
                if (insideRoot.exists()) insideRoot else File(arg)
            }
            else -> File(current, arg)
        }
        return try {
            candidate.canonicalFile
        } catch (_: Exception) {
            candidate
        }
    }

    private fun splitCommand(input: String): List<String> {
        val result = mutableListOf<String>()
        val regex = Regex("""[^\s"']+|"([^"]*)"|'([^']*)'""")
        regex.findAll(input).forEach { match ->
            result.add(
                match.groups[1]?.value
                    ?: match.groups[2]?.value
                    ?: match.value
            )
        }
        return result
    }

    private fun buildHelpText(isGerman: Boolean): String = if (isGerman) {
        """
        \u001B[1;33mtUx Shell-Hilfe (Ubuntu 24.04 LTS Prototyp)\u001B[0m
        \u001B[32mtux-info\u001B[0m       System-, ABI- und Umgebungsstatus anzeigen
        \u001B[32mtux-limits\u001B[0m     Technische Einschränkungen (Android/PRoot/apt)
        \u001B[32mtux-storage\u001B[0m    Freigegebenen Android-Ordner (SAF) prüfen
        \u001B[32mlsb_release\u001B[0m    Ubuntu-Profil-Metadaten anzeigen
        \u001B[32mwhoami / pwd\u001B[0m   Benutzer & Arbeitsverzeichnis anzeigen
        \u001B[32mcd / ls / cat\u001B[0m  Echte Dateibefehle im isolierten Home-Ordner
        \u001B[32muname -a / id\u001B[0m  Echte Android-Kernel-/Sandbox-Ausgabe
        \u001B[32mclear\u001B[0m          Terminal-Ausgabe leeren
        \u001B[32mexit\u001B[0m           Aktuelle Sitzung beenden
        """.trimIndent()
    } else {
        """
        \u001B[1;33mtUx Shell Help (Ubuntu 24.04 LTS Prototype)\u001B[0m
        \u001B[32mtux-info\u001B[0m       Show system, ABI, and environment status
        \u001B[32mtux-limits\u001B[0m     Show technical limitations (Android/PRoot/apt)
        \u001B[32mtux-storage\u001B[0m    Inspect granted Android folder (SAF)
        \u001B[32mlsb_release\u001B[0m    Show Ubuntu profile metadata
        \u001B[32mwhoami / pwd\u001B[0m   Show user & working directory
        \u001B[32mcd / ls / cat\u001B[0m  Real file commands inside isolated home dir
        \u001B[32muname -a / id\u001B[0m  Real Android kernel & sandbox output
        \u001B[32mclear\u001B[0m          Clear terminal output
        \u001B[32mexit\u001B[0m           Close current session
        """.trimIndent()
    }

    private fun buildInfoText(username: String, isGerman: Boolean): String {
        val r = deviceInspector.inspect()
        val armLabel = if (r.isArm64) "ARM64 ✓" else "${r.primaryAbi} (non-ARM64)"
        return if (isGerman) {
            """
            \u001B[1;35m  ┌─────────┐\u001B[0m   \u001B[1;32m$username@tux-ubuntu\u001B[0m
            \u001B[1;35m  │  \u001B[1;33m>_\u001B[1;35m     │\u001B[0m   ────────────────────────
            \u001B[1;35m  └─────────┘\u001B[0m   OS:      Ubuntu 24.04.2 LTS (Profil)
                            Host:    ${r.deviceModel}
                            Android: ${r.androidVersion} (API ${r.sdkInt}, target ${r.targetSdk})
                            ABI:     $armLabel
                            CPU/RAM: ${r.cpuCores} Kerne / ${r.totalRamMb} MB
                            Speicher:${r.freeStorageMb} MB frei / ${r.totalStorageMb} MB
                            Rootfs:  ${if (r.rootfsExists) "${r.rootfsSizeKb} KB (isoliert)" else "nicht erstellt"}
                            PRoot:   ${if (r.prootBundled) "gebündelt" else "nicht gebündelt (Prototyp)"}
                            Engine:  /system/bin/sh (ohne Root)
            """.trimIndent()
        } else {
            """
            \u001B[1;35m  ┌─────────┐\u001B[0m   \u001B[1;32m$username@tux-ubuntu\u001B[0m
            \u001B[1;35m  │  \u001B[1;33m>_\u001B[1;35m     │\u001B[0m   ────────────────────────
            \u001B[1;35m  └─────────┘\u001B[0m   OS:      Ubuntu 24.04.2 LTS (Profile)
                            Host:    ${r.deviceModel}
                            Android: ${r.androidVersion} (API ${r.sdkInt}, target ${r.targetSdk})
                            ABI:     $armLabel
                            CPU/RAM: ${r.cpuCores} cores / ${r.totalRamMb} MB
                            Storage: ${r.freeStorageMb} MB free / ${r.totalStorageMb} MB
                            Rootfs:  ${if (r.rootfsExists) "${r.rootfsSizeKb} KB (isolated)" else "missing"}
                            PRoot:   ${if (r.prootBundled) "bundled" else "not bundled (prototype)"}
                            Engine:  /system/bin/sh (rootless)
            """.trimIndent()
        }
    }

    private fun buildLimitsText(isGerman: Boolean): String = if (isGerman) {
        """
        \u001B[1;33m[tUx Technische Einschränkungen]\u001B[0m
        1. Linux-Programme & PRoot:
           Ab Android 10+ (targetSdk >= 29) blockiert SELinux/W^X das direkte
           Ausführen heruntergeladener Binärdateien aus dem App-Speicher.
           Echte Ubuntu-ELF-Programme (glibc) benötigen ein gebündeltes
           ARM64-PRoot-Binary + Ubuntu-rootfs (APK/AAB).
        2. apt-Paketverwaltung:
           Nicht aktiv im Prototyp — kein Nachladen externer ausführbarer
           Dateien (Google Play DCL-Richtlinie) und kein gebündeltes rootfs.
        3. Hintergrundprozesse:
           Android 12+ Phantom Process Killer (max. 32 Subprozesse), Doze
           und Hersteller-Energiesparmodi können Langzeitprozesse beenden.
           tUx nutzt dafür einen optionalen Foreground Service.
        4. Dateizugriff:
           Nur über Android Scoped Storage / Storage Access Framework (SAF)
           nach ausdrücklicher Zustimmung des Benutzers.
        """.trimIndent()
    } else {
        """
        \u001B[1;33m[tUx Technical Limitations]\u001B[0m
        1. Linux Programs & PRoot:
           On Android 10+ (targetSdk >= 29), SELinux/W^X blocks executing
           downloaded binaries from app-writable storage. Genuine glibc
           Ubuntu binaries require a bundled ARM64 PRoot + rootfs in APK/AAB.
        2. apt Package Management:
           Unavailable in this standalone prototype — external runtime
           binary downloads violate Google Play DCL policy.
        3. Background Processes:
           Android 12+ Phantom Process Killer, Doze mode, and OEM battery
           savers can terminate child processes. tUx offers an optional
           Foreground Service to reduce interruptions.
        4. File Access:
           Restricted to Android Scoped Storage / Storage Access Framework
           (SAF) with explicit user folder consent.
        """.trimIndent()
    }

    private fun buildAptConstraintMessage(args: List<String>, isGerman: Boolean): String {
        val action = args.joinToString(" ").ifBlank { "(no args)" }
        return if (isGerman) {
            """
            \u001B[31mE:\u001B[0m apt ($action) ist in diesem eigenständigen Prototyp nicht aktiv.
            \u001B[33mGrund:\u001B[0m Es ist noch kein vollständiges Ubuntu-24.04-ARM64-rootfs samt PRoot
            im APK gebündelt. Außerdem verbietet Android/Play-Policy (W^X / DCL) das
            Nachladen ausführbarer Binärdateien zur Laufzeit.
            \u001B[36mHinweis:\u001B[0m Öffne 'Einstellungen → Technische Einschränkungen' oder nutze 'tux-limits'.
            """.trimIndent()
        } else {
            """
            \u001B[31mE:\u001B[0m apt ($action) is not active in this standalone prototype.
            \u001B[33mReason:\u001B[0m A full Ubuntu 24.04 ARM64 rootfs with PRoot is not yet bundled
            inside the APK. Android/Play policy (W^X / DCL) also prohibits downloading
            executable binaries at runtime.
            \u001B[36mTip:\u001B[0m Open 'Settings → Technical Limitations' or run 'tux-limits'.
            """.trimIndent()
        }
    }

    private fun inspectGrantedStorage(uriString: String?, isGerman: Boolean): String {
        if (uriString.isNullOrBlank()) {
            return if (isGerman) {
                "Kein Android-Ordner freigegeben. Bitte in den Einstellungen über SAF auswählen."
            } else {
                "No Android folder granted yet. Select one via SAF in Settings."
            }
        }
        return try {
            val treeUri = Uri.parse(uriString)
            val docId = DocumentsContract.getTreeDocumentId(treeUri)
            val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, docId)
            val names = mutableListOf<String>()
            context.contentResolver.query(
                childrenUri,
                arrayOf(DocumentsContract.Document.COLUMN_DISPLAY_NAME),
                null,
                null,
                null
            )?.use { cursor ->
                while (cursor.moveToNext() && names.size < 25) {
                    names.add(cursor.getString(0) ?: "?")
                }
            }
            if (names.isEmpty()) {
                if (isGerman) "Freigegebener Ordner ist leer oder nicht lesbar." else "Granted folder is empty or unreadable."
            } else {
                val header = if (isGerman) "Freigegebener Ordner ($docId):" else "Granted folder ($docId):"
                "$header\n" + names.joinToString("\n") { "  • $it" }
            }
        } catch (e: Exception) {
            if (isGerman) {
                "Fehler beim Lesen des freigegebenen Ordners: ${e.message}"
            } else {
                "Error reading granted folder: ${e.message}"
            }
        }
    }
}
