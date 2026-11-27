package com.example.macro

import android.Manifest
import android.app.AppOpsManager
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Process
import android.provider.Settings
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.toBitmap

data class InstalledAppOption(
    val packageName: String,
    val appName: String,
    val isInstalled: Boolean = true
)

object MacroPermissionHelper {

    val popularAppPresets: List<InstalledAppOption> = listOf(
        InstalledAppOption("com.discord", "Discord", isInstalled = false),
        InstalledAppOption("com.whatsapp", "WhatsApp", isInstalled = false),
        InstalledAppOption("com.instagram.android", "Instagram", isInstalled = false),
        InstalledAppOption("com.zhiliaoapp.musically", "TikTok", isInstalled = false),
        InstalledAppOption("com.google.android.youtube", "YouTube", isInstalled = false),
        InstalledAppOption("com.spotify.music", "Spotify", isInstalled = false),
        InstalledAppOption("com.twitter.android", "X (Twitter)", isInstalled = false),
        InstalledAppOption("tv.twitch.android.app", "Twitch", isInstalled = false),
        InstalledAppOption("com.android.chrome", "Chrome", isInstalled = false)
    )

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun hasUsageStatsPermission(context: Context): Boolean {
        val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as? AppOpsManager ?: return false
        val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            appOps.unsafeCheckOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName
            )
        } else {
            @Suppress("DEPRECATION")
            appOps.checkOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName
            )
        }
        return mode == AppOpsManager.MODE_ALLOWED
    }

    fun hasAllMacroPermissions(context: Context): Boolean =
        hasNotificationPermission(context) && hasUsageStatsPermission(context)

    fun openUsageAccessSettings(context: Context) {
        val packageIntent = Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).apply {
            data = Uri.fromParts("package", context.packageName, null)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val genericIntent = Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(packageIntent) }
            .onFailure { runCatching { context.startActivity(genericIntent) } }
    }

    fun openAppNotificationSettings(context: Context) {
        val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        } else {
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.fromParts("package", context.packageName, null)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        }
        runCatching { context.startActivity(intent) }
    }

    fun querySelectableApps(context: Context): List<InstalledAppOption> {
        val pm = context.packageManager
        val installedMap = linkedMapOf<String, InstalledAppOption>()

        val categories = listOf(Intent.CATEGORY_LAUNCHER, Intent.CATEGORY_INFO)
        for (cat in categories) {
            val queryIntent = Intent(Intent.ACTION_MAIN, null).apply { addCategory(cat) }
            val resolved = runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    pm.queryIntentActivities(queryIntent, PackageManager.ResolveInfoFlags.of(0L))
                } else {
                    @Suppress("DEPRECATION")
                    pm.queryIntentActivities(queryIntent, 0)
                }
            }.getOrDefault(emptyList())

            for (info in resolved) {
                val pkg = info.activityInfo?.packageName ?: continue
                if (pkg == context.packageName) continue
                val label = info.loadLabel(pm)?.toString()?.trim().orEmpty().ifBlank { pkg }
                if (!installedMap.containsKey(pkg)) {
                    installedMap[pkg] = InstalledAppOption(
                        packageName = pkg,
                        appName = label,
                        isInstalled = true
                    )
                }
            }
        }

        val installedApps = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getInstalledApplications(PackageManager.ApplicationInfoFlags.of(0L))
            } else {
                @Suppress("DEPRECATION")
                pm.getInstalledApplications(0)
            }
        }.getOrDefault(emptyList())

        for (appInfo in installedApps) {
            val pkg = appInfo.packageName ?: continue
            if (pkg == context.packageName || installedMap.containsKey(pkg)) continue
            val isUserApp = (appInfo.flags and ApplicationInfo.FLAG_SYSTEM) == 0
            val hasLaunchIntent = pm.getLaunchIntentForPackage(pkg) != null
            if (isUserApp || hasLaunchIntent) {
                val label = pm.getApplicationLabel(appInfo)?.toString()?.trim().orEmpty().ifBlank { pkg }
                installedMap[pkg] = InstalledAppOption(
                    packageName = pkg,
                    appName = label,
                    isInstalled = true
                )
            }
        }

        val installedSorted = installedMap.values.sortedBy { it.appName.lowercase() }
        val presetsNotInstalled = popularAppPresets.filter { !installedMap.containsKey(it.packageName) }
        return installedSorted + presetsNotInstalled
    }

    fun loadAppIconBitmap(context: Context, packageName: String): ImageBitmap? {
        if (packageName.isBlank()) return null
        return runCatching {
            val drawable = context.packageManager.getApplicationIcon(packageName)
            drawable.toBitmap(width = 96, height = 96).asImageBitmap()
        }.getOrNull()
    }
}
