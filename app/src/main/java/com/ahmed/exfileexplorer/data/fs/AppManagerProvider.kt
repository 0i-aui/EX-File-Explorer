package com.ahmed.exfileexplorer.data.fs

import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.graphics.drawable.Drawable
import android.os.Build
import java.io.File

data class InstalledAppEntry(
    val label: String,
    val packageName: String,
    val versionName: String,
    val versionCode: Long,
    val apkPath: String,
    val apkSize: Long,
    val isSystemApp: Boolean,
    val targetSdk: Int,
    val lastUpdated: Long,
    val icon: Drawable?
)

object AppManagerProvider {

    fun loadInstalledApps(context: Context, includeSystem: Boolean): List<InstalledAppEntry> {
        val pm = context.packageManager
        val packages = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getInstalledPackages(PackageManager.PackageInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                pm.getInstalledPackages(0)
            }
        }.getOrDefault(emptyList())

        return packages.mapNotNull { pkg ->
            val appInfo = pkg.applicationInfo ?: return@mapNotNull null
            val isSystem = (appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0
            if (isSystem && !includeSystem) return@mapNotNull null
            val label = runCatching { pm.getApplicationLabel(appInfo).toString() }.getOrDefault(pkg.packageName)
            val apkPath = appInfo.sourceDir ?: return@mapNotNull null
            val apkFile = File(apkPath)
            val versionCode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                pkg.longVersionCode
            } else {
                @Suppress("DEPRECATION")
                pkg.versionCode.toLong()
            }
            InstalledAppEntry(
                label = label,
                packageName = pkg.packageName,
                versionName = pkg.versionName ?: "1.0",
                versionCode = versionCode,
                apkPath = apkPath,
                apkSize = runCatching { apkFile.length() }.getOrDefault(0L),
                isSystemApp = isSystem,
                targetSdk = appInfo.targetSdkVersion,
                lastUpdated = pkg.lastUpdateTime,
                icon = runCatching { pm.getApplicationIcon(appInfo) }.getOrNull()
            )
        }.sortedWith(compareBy<InstalledAppEntry> { it.isSystemApp }.thenBy { it.label.lowercase() })
    }

    fun inspectApk(context: Context, apkPath: String): ApkInspectionResult? {
        val pm = context.packageManager
        val info = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageArchiveInfo(
                    apkPath,
                    PackageManager.PackageInfoFlags.of(PackageManager.GET_PERMISSIONS.toLong())
                )
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageArchiveInfo(apkPath, PackageManager.GET_PERMISSIONS)
            }
        }.getOrNull() ?: return null

        val appInfo = info.applicationInfo?.apply {
            sourceDir = apkPath
            publicSourceDir = apkPath
        }
        val label = appInfo?.let { runCatching { pm.getApplicationLabel(it).toString() }.getOrNull() } ?: info.packageName
        val icon = appInfo?.let { runCatching { pm.getApplicationIcon(it) }.getOrNull() }
        val versionCode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) info.longVersionCode else {
            @Suppress("DEPRECATION") info.versionCode.toLong()
        }
        return ApkInspectionResult(
            appName = label,
            packageName = info.packageName,
            versionName = info.versionName ?: "—",
            versionCode = versionCode,
            minSdk = appInfo?.minSdkVersion ?: 0,
            targetSdk = appInfo?.targetSdkVersion ?: 0,
            permissions = info.requestedPermissions?.toList() ?: emptyList(),
            icon = icon,
            fileSize = File(apkPath).length()
        )
    }
}

data class ApkInspectionResult(
    val appName: String,
    val packageName: String,
    val versionName: String,
    val versionCode: Long,
    val minSdk: Int,
    val targetSdk: Int,
    val permissions: List<String>,
    val icon: Drawable?,
    val fileSize: Long
)
