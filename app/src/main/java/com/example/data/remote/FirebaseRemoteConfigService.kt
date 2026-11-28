package com.example.data.remote

import android.content.Context
import android.util.Log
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
    }

    /**
     * Checks if current version is 2 or more versions behind.
     * Evaluates both version code difference and patch/minor difference in version name.
     */
    fun isTwoOrMoreVersionsBehind(currentCode: Int, currentName: String): Boolean {
        // 1. If explicit minRequiredVersionCode is set and higher than currentCode
        if (minRequiredVersionCode > 0 && currentCode < minRequiredVersionCode) {
            return true
        }

        // 2. If latestVersionCode is 2 or more ahead of currentCode
        if (latestVersionCode > 0 && (latestVersionCode - currentCode) >= 2) {
            return true
        }

        // 3. Compare semantic version names (e.g., "0.1.0" vs "0.1.2")
        val currentParsed = parseSemanticVersion(currentName)
        val latestParsed = parseSemanticVersion(latestVersionName)
        if (currentParsed != null && latestParsed != null) {
            val (curMaj, curMin, curPatch) = currentParsed
            val (latMaj, latMin, latPatch) = latestParsed

            if (curMaj < latMaj) return true
            if (curMaj == latMaj && curMin < latMin) return true
            if (curMaj == latMaj && curMin == latMin && (latPatch - curPatch) >= 2) {
                return true
            }
        }

        // 4. Also check minRequiredVersionName if provided
        val minParsed = parseSemanticVersion(minRequiredVersionName)
        if (currentParsed != null && minParsed != null) {
            val (curMaj, curMin, curPatch) = currentParsed
            val (minMaj, minMin, minPatch) = minParsed

            if (curMaj < minMaj) return true
            if (curMaj == minMaj && curMin < minMin) return true
            if (curMaj == minMaj && curMin == minMin && curPatch < minPatch) return true
        }

        return false
    }

    private fun parseSemanticVersion(name: String): Triple<Int, Int, Int>? {
        val clean = name.trim().removePrefix("v").removePrefix("V")
        val parts = clean.split(".")
        if (parts.size < 2) return null
        val maj = parts.getOrNull(0)?.toIntOrNull() ?: return null
        val min = parts.getOrNull(1)?.toIntOrNull() ?: return null
        val patch = parts.getOrNull(2)?.takeWhile { it.isDigit() }?.toIntOrNull() ?: 0
        return Triple(maj, min, patch)
    }
}

class FirebaseRemoteConfigService(private val context: Context) {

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
                        KEY_LATEST_VERSION_CODE to 4L,
                        KEY_MIN_REQUIRED_VERSION_NAME to "0.1.0",
                        KEY_LATEST_VERSION_NAME to "0.1.2",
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
            latestVersionCode = 4L,
            minRequiredVersionName = "0.1.0",
            latestVersionName = "0.1.2"
        )

        return try {
            suspendCancellableCoroutine { continuation ->
                config.fetchAndActivate()
                    .addOnCompleteListener { task ->
                        val minCode = config.getLong(KEY_MIN_REQUIRED_VERSION_CODE)
                        val latestCode = config.getLong(KEY_LATEST_VERSION_CODE)
                        val minName = config.getString(KEY_MIN_REQUIRED_VERSION_NAME).ifBlank { "0.1.0" }
                        val latestName = config.getString(KEY_LATEST_VERSION_NAME).ifBlank { "0.1.2" }
                        val patreonUrl = config.getString(KEY_PATREON_URL).ifBlank {
                            AppVersionPolicy.DEFAULT_PATREON_URL
                        }

                        val policy = AppVersionPolicy(
                            minRequiredVersionCode = if (minCode > 0) minCode else 1L,
                            latestVersionCode = if (latestCode > 0) latestCode else 4L,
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
                latestVersionCode = 4L,
                minRequiredVersionName = "0.1.0",
                latestVersionName = "0.1.2"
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
