package com.example.core.runtime

import android.app.ActivityManager
import android.content.Context
import android.os.Build
import android.os.StatFs
import com.example.core.model.DeviceReport
import java.io.File

/**
 * Collects real device architecture, Android version, storage, RAM, and sandbox
 * capability facts without requiring root privileges.
 */
class DeviceInspector(
    private val context: Context,
    private val paths: EnvironmentPaths
) {
    fun inspect(): DeviceReport {
        val abis = Build.SUPPORTED_ABIS?.toList().orEmpty()
        val primaryAbi = abis.firstOrNull() ?: "unknown"
        val isArm64 = abis.any { it.equals("arm64-v8a", ignoreCase = true) }

        val statFs = try {
            StatFs(context.filesDir.absolutePath)
        } catch (_: Exception) {
            null
        }
        val freeMb = statFs?.let { (it.availableBlocksLong * it.blockSizeLong) / (1024L * 1024L) } ?: 0L
        val totalMb = statFs?.let { (it.blockCountLong * it.blockSizeLong) / (1024L * 1024L) } ?: 0L

        val ramInfo = ActivityManager.MemoryInfo()
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        am?.getMemoryInfo(ramInfo)
        val totalRamMb = ramInfo.totalMem / (1024L * 1024L)

        val nativeSh = File("/system/bin/sh").let { it.exists() && it.canExecute() }
        val prootBundled = File(context.applicationInfo.nativeLibraryDir, "libproot.so").exists()
        val rooted = detectSuBinary()

        return DeviceReport(
            primaryAbi = primaryAbi,
            supportedAbis = abis,
            isArm64 = isArm64,
            androidVersion = Build.VERSION.RELEASE ?: "unknown",
            sdkInt = Build.VERSION.SDK_INT,
            targetSdk = context.applicationInfo.targetSdkVersion,
            deviceModel = "${Build.MANUFACTURER} ${Build.MODEL}".trim(),
            cpuCores = Runtime.getRuntime().availableProcessors(),
            freeStorageMb = freeMb,
            totalStorageMb = totalMb,
            totalRamMb = totalRamMb,
            isRootedDetected = rooted,
            rootfsExists = paths.isInitialized(),
            rootfsSizeKb = paths.resolveSizeKb(),
            nativeShAvailable = nativeSh,
            prootBundled = prootBundled
        )
    }

    private fun detectSuBinary(): Boolean {
        val candidates = listOf(
            "/system/bin/su",
            "/system/xbin/su",
            "/sbin/su",
            "/system/app/Superuser.apk"
        )
        return candidates.any { File(it).exists() }
    }
}
