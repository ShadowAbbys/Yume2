package com.example

import com.example.data.remote.AppVersionPolicy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppVersionPolicyTest {

    @Test
    fun `isOutdatedVersion detects any client older than latestVersionName or latestVersionCode`() {
        val policy = AppVersionPolicy(
            minRequiredVersionCode = 1L,
            latestVersionCode = 8L,
            minRequiredVersionName = "0.1.0",
            latestVersionName = "0.2.8",
            patreonUrl = "https://www.patreon.com/c/yumechat"
        )

        // 1 version behind by semantic version name (0.2.7 vs 0.2.8) -> blocked
        assertTrue(policy.isOutdatedVersion(currentCode = 8, currentName = "0.2.7"))

        // 1 version behind by version code (7 vs 8) -> blocked
        assertTrue(policy.isOutdatedVersion(currentCode = 7, currentName = "0.2.8"))

        // Multiple versions behind (0.1.1 vs 0.2.8) -> blocked
        assertTrue(policy.isOutdatedVersion(currentCode = 1, currentName = "0.1.1"))

        // Up to date (0.2.8, code 8) -> allowed
        assertFalse(policy.isOutdatedVersion(currentCode = 8, currentName = "0.2.8"))

        // Compatibility wrapper matches isOutdatedVersion
        assertTrue(policy.isTwoOrMoreVersionsBehind(currentCode = 7, currentName = "0.2.7"))
        assertFalse(policy.isTwoOrMoreVersionsBehind(currentCode = 8, currentName = "0.2.8"))
    }

    @Test
    fun `isOutdatedVersion detects clients below minRequiredVersionCode`() {
        val policy = AppVersionPolicy(
            minRequiredVersionCode = 5L,
            latestVersionCode = 5L,
            minRequiredVersionName = "0.2.5",
            latestVersionName = "0.2.5"
        )

        // Current code 4 is below min required 5 -> blocked
        assertTrue(policy.isOutdatedVersion(currentCode = 4, currentName = "0.2.5"))

        // Current code 5 meets min required and latest -> allowed
        assertFalse(policy.isOutdatedVersion(currentCode = 5, currentName = "0.2.5"))
    }

    @Test
    fun `default Patreon URL points to YumeChat Patreon`() {
        assertEquals("https://www.patreon.com/c/yumechat", AppVersionPolicy.DEFAULT_PATREON_URL)
    }
}
