package com.example.data.remote

import android.content.Context
import android.util.Log
import com.example.BuildConfig
import com.google.firebase.FirebaseApp
import com.google.firebase.remoteconfig.FirebaseRemoteConfig
import com.google.firebase.remoteconfig.FirebaseRemoteConfigSettings
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

data class AppVersionPolicy(
    val minRequiredVersionCode: Long,
    val latestVersionCode: Long,
    val minRequiredVersionName: String,
    val latestVersionName: String,
    val patreonUrl: String = DEFAULT_PATREON_URL
) {
    companion object {
        const val DEFAULT_PATREON_URL = "https://www.patreon.com/c/yumechat"

        fun parseSemanticVersion(name: String): Triple<Int, Int, Int>? {
            val clean = name.trim().removePrefix("v").removePrefix("V")
            val parts = clean.split(".")
            if (parts.size < 2) return null
            val maj = parts.getOrNull(0)?.toIntOrNull() ?: return null
            val min = parts.getOrNull(1)?.toIntOrNull() ?: return null
            val patch = parts.getOrNull(2)?.takeWhile { it.isDigit() }?.toIntOrNull() ?: 0
            return Triple(maj, min, patch)
        }

        fun isSemanticVersionOlder(currentName: String, targetName: String): Boolean {
            val cur = parseSemanticVersion(currentName) ?: return false
            val target = parseSemanticVersion(targetName) ?: return false
            if (cur.first != target.first) return cur.first < target.first
            if (cur.second != target.second) return cur.second < target.second
            return cur.third < target.third
        }
    }

    /**
     * Returns true when the running app version is older than either the minimum required version
     * or the latest available version, disabling all previous versions whenever a new version ships.
     */
    fun isOutdatedVersion(currentCode: Int, currentName: String): Boolean {
        // 1. Explicit minRequiredVersionCode enforcement
        if (minRequiredVersionCode > 0 && currentCode < minRequiredVersionCode) {
            return true
        }

        // 2. Any version code strictly behind latestVersionCode is disabled
        if (latestVersionCode > 0 && currentCode < latestVersionCode) {
            return true
        }

        // 3. Any semantic version name strictly older than latestVersionName is disabled
        if (isSemanticVersionOlder(currentName, latestVersionName)) {
            return true
        }

        // 4. Also check minRequiredVersionName if provided
        if (isSemanticVersionOlder(currentName, minRequiredVersionName)) {
            return true
        }

        return false
    }

    /**
     * Kept for compatibility; delegates to [isOutdatedVersion] so all previous versions are blocked.
     */
    fun isTwoOrMoreVersionsBehind(currentCode: Int, currentName: String): Boolean =
        isOutdatedVersion(currentCode, currentName)
}

class FirebaseRemoteConfigService(private val context: Context) {

    private val defaultLatestCode: Long = BuildConfig.VERSION_CODE.toLong()
    private val defaultLatestName: String = BuildConfig.VERSION_NAME

    private val remoteConfig: FirebaseRemoteConfig? by lazy {
        try {
            if (FirebaseApp.getApps(context).isEmpty()) {
                FirebaseApp.initializeApp(context)
            }
            FirebaseRemoteConfig.getInstance().apply {
                val settings = FirebaseRemoteConfigSettings.Builder()
                    .setMinimumFetchIntervalInSeconds(0)
                    .setFetchTimeoutInSeconds(5)
                    .build()
                setConfigSettingsAsync(settings)
                setDefaultsAsync(
                    mapOf(
                        KEY_MIN_REQUIRED_VERSION_CODE to 1L,
                        KEY_LATEST_VERSION_CODE to defaultLatestCode,
                        KEY_MIN_REQUIRED_VERSION_NAME to "0.1.0",
                        KEY_LATEST_VERSION_NAME to defaultLatestName,
                        KEY_PATREON_URL to AppVersionPolicy.DEFAULT_PATREON_URL
                    )
                )
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to initialize FirebaseRemoteConfig", e)
            null
        }
    }

    suspend fun fetchAppVersionPolicy(): AppVersionPolicy {
        val config = remoteConfig ?: return AppVersionPolicy(
            minRequiredVersionCode = 1L,
            latestVersionCode = defaultLatestCode,
            minRequiredVersionName = "0.1.0",
            latestVersionName = defaultLatestName
        )

        return try {
            suspendCancellableCoroutine { continuation ->
                config.fetchAndActivate()
                    .addOnCompleteListener { _ ->
                        val minCode = config.getLong(KEY_MIN_REQUIRED_VERSION_CODE)
                        val latestCode = config.getLong(KEY_LATEST_VERSION_CODE)
                        val minName = config.getString(KEY_MIN_REQUIRED_VERSION_NAME).ifBlank { "0.1.0" }
                        val latestName = config.getString(KEY_LATEST_VERSION_NAME).ifBlank { defaultLatestName }
                        val patreonUrl = config.getString(KEY_PATREON_URL).ifBlank {
                            AppVersionPolicy.DEFAULT_PATREON_URL
                        }

                        val policy = AppVersionPolicy(
                            minRequiredVersionCode = if (minCode > 0) minCode else 1L,
                            latestVersionCode = if (latestCode > 0) latestCode else defaultLatestCode,
                            minRequiredVersionName = minName,
                            latestVersionName = latestName,
                            patreonUrl = patreonUrl
                        )
                        if (continuation.isActive) {
                            continuation.resume(policy)
                        }
                    }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error fetching Firebase Remote Config, returning default policy", e)
            AppVersionPolicy(
                minRequiredVersionCode = 1L,
                latestVersionCode = defaultLatestCode,
                minRequiredVersionName = "0.1.0",
                latestVersionName = defaultLatestName
            )
        }
    }

    companion object {
        const val TAG = "RemoteConfigService"
        const val KEY_MIN_REQUIRED_VERSION_CODE = "min_required_version_code"
        const val KEY_LATEST_VERSION_CODE = "latest_version_code"
        const val KEY_MIN_REQUIRED_VERSION_NAME = "min_required_version_name"
        const val KEY_LATEST_VERSION_NAME = "latest_version_name"
        const val KEY_PATREON_URL = "patreon_url"
    }
}
