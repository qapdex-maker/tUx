package com.example.core.runtime

import android.content.Context
import java.io.File

/**
 * Manages the isolated app-internal filesystem layout for tUx, keeping the
 * Android app state strictly separated from the Ubuntu LTS guest directory tree.
 */
class EnvironmentPaths(context: Context) {
    val baseDir: File = File(context.filesDir, "tux")
    val rootfsDir: File = File(baseDir, "rootfs")
    val etcDir: File = File(rootfsDir, "etc")
    val tuxMetaDir: File = File(etcDir, "tux")
    val homeRootDir: File = File(rootfsDir, "home")
    val tmpDir: File = File(rootfsDir, "tmp")
    val varDir: File = File(rootfsDir, "var")
    val aptDir: File = File(varDir, "lib/apt/lists")
    val usrBinDir: File = File(rootfsDir, "usr/bin")
    val sharedMountDir: File = File(baseDir, "shared")
    val sessionsFile: File = File(baseDir, "sessions.json")
    val markerFile: File = File(tuxMetaDir, "installed.json")

    fun homeDirFor(username: String): File {
        val safe = sanitizeUsername(username)
        return File(homeRootDir, safe)
    }

    fun isInitialized(): Boolean =
        markerFile.exists() && etcDir.exists() && homeRootDir.exists()

    fun displayPath(absolutePath: String, username: String): String {
        val home = homeDirFor(username).absolutePath
        val root = rootfsDir.absolutePath
        return when {
            absolutePath == home -> "~"
            absolutePath.startsWith("$home/") -> "~" + absolutePath.removePrefix(home)
            absolutePath == root -> "/"
            absolutePath.startsWith("$root/") -> absolutePath.removePrefix(root)
            else -> absolutePath
        }
    }

    fun resolveSizeKb(): Long {
        if (!rootfsDir.exists()) return 0L
        var bytes = 0L
        rootfsDir.walkTopDown().forEach { if (it.isFile) bytes += it.length() }
        return (bytes + 1023L) / 1024L
    }

    companion object {
        private val USERNAME_REGEX = Regex("^[a-z_][a-z0-9_-]{0,31}$")

        fun isValidUsername(raw: String): Boolean =
            USERNAME_REGEX.matches(raw.trim())

        fun sanitizeUsername(raw: String): String {
            val cleaned = raw.trim().lowercase().replace(Regex("[^a-z0-9_-]"), "")
            return if (cleaned.isEmpty() || !cleaned.first().isLetter() && cleaned.first() != '_') {
                "ubuntu"
            } else {
                cleaned.take(32)
            }
        }
    }
}
