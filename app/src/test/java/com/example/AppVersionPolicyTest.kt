package com.example

import com.example.data.remote.AppVersionPolicy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppVersionPolicyTest {

    @Test
    fun `isTwoOrMoreVersionsBehind detects clients 2 versions behind by semantic version name`() {
        val policy = AppVersionPolicy(
            minRequiredVersionCode = 1L,
            latestVersionCode = 4L,
            minRequiredVersionName = "0.1.0",
            latestVersionName = "0.1.4",
            patreonUrl = "https://www.patreon.com/c/yumechat"
        )

        // 2 versions behind (0.1.2 vs 0.1.4) -> blocked
        assertTrue(policy.isTwoOrMoreVersionsBehind(currentCode = 2, currentName = "0.1.2"))

        // 3 versions behind (0.1.1 vs 0.1.4) -> blocked
        assertTrue(policy.isTwoOrMoreVersionsBehind(currentCode = 1, currentName = "0.1.1"))

        // Only 1 version behind (0.1.3 vs 0.1.4) -> not blocked
        assertFalse(policy.isTwoOrMoreVersionsBehind(currentCode = 3, currentName = "0.1.3"))

        // Up to date (0.1.4 vs 0.1.4) -> not blocked
        assertFalse(policy.isTwoOrMoreVersionsBehind(currentCode = 4, currentName = "0.1.4"))
    }

    @Test
    fun `isTwoOrMoreVersionsBehind detects clients below minRequiredVersionCode`() {
        val policy = AppVersionPolicy(
            minRequiredVersionCode = 5L,
            latestVersionCode = 6L,
            minRequiredVersionName = "0.1.5",
            latestVersionName = "0.1.6"
        )

        // Current code 4 is below min required 5 -> blocked
        assertTrue(policy.isTwoOrMoreVersionsBehind(currentCode = 4, currentName = "0.1.5"))

        // Current code 5 meets min required -> not blocked
        assertFalse(policy.isTwoOrMoreVersionsBehind(currentCode = 5, currentName = "0.1.5"))
    }

    @Test
    fun `default Patreon URL points to YumeChat Patreon`() {
        assertEquals("https://www.patreon.com/c/yumechat", AppVersionPolicy.DEFAULT_PATREON_URL)
    }
}
