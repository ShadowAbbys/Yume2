package com.example

import com.example.data.remote.AppVersionPolicy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {
  @Test
  fun addition_isCorrect() {
    assertEquals(4, 2 + 2)
  }

  @Test
  fun `version policy detects client 2 or more versions behind by semantic version`() {
    val policy = AppVersionPolicy(
      minRequiredVersionCode = 1L,
      latestVersionCode = 4L,
      minRequiredVersionName = "0.1.0",
      latestVersionName = "0.1.3"
    )

    // Current version 0.1.1 is 2 versions behind 0.1.3 -> should be true
    assertTrue(policy.isTwoOrMoreVersionsBehind(currentCode = 2, currentName = "0.1.1"))

    // Current version 0.1.0 is 3 versions behind 0.1.3 -> should be true
    assertTrue(policy.isTwoOrMoreVersionsBehind(currentCode = 1, currentName = "0.1.0"))

    // Current version 0.1.2 is 1 version behind 0.1.3 -> should be false
    assertFalse(policy.isTwoOrMoreVersionsBehind(currentCode = 3, currentName = "0.1.2"))

    // Current version 0.1.3 is up to date -> should be false
    assertFalse(policy.isTwoOrMoreVersionsBehind(currentCode = 4, currentName = "0.1.3"))
  }

  @Test
  fun `version policy enforces minRequiredVersionCode`() {
    val policy = AppVersionPolicy(
      minRequiredVersionCode = 5L,
      latestVersionCode = 5L,
      minRequiredVersionName = "0.1.5",
      latestVersionName = "0.1.5"
    )

    // Client with versionCode 3 is below minRequiredVersionCode 5
    assertTrue(policy.isTwoOrMoreVersionsBehind(currentCode = 3, currentName = "0.1.3"))
    assertFalse(policy.isTwoOrMoreVersionsBehind(currentCode = 5, currentName = "0.1.5"))
  }

  @Test
  fun `username cooldown enforces 15 days for normal users and exempts developers`() {
    val now = System.currentTimeMillis()
    val fiveDaysAgo = now - (5L * 24 * 60 * 60 * 1000L)
    val sixteenDaysAgo = now - (16L * 24 * 60 * 60 * 1000L)

    // Never changed before -> allowed
    assertTrue(com.example.data.preferences.ApiConfigStore.canChangeUsername(0L, isDeveloper = false))
    assertEquals(0, com.example.data.preferences.ApiConfigStore.getDaysUntilNextUsernameChange(0L, isDeveloper = false))

    // Changed 5 days ago, regular user -> blocked
    assertFalse(com.example.data.preferences.ApiConfigStore.canChangeUsername(fiveDaysAgo, isDeveloper = false))
    assertEquals(10, com.example.data.preferences.ApiConfigStore.getDaysUntilNextUsernameChange(fiveDaysAgo, isDeveloper = false))

    // Changed 5 days ago, developer -> allowed anytime
    assertTrue(com.example.data.preferences.ApiConfigStore.canChangeUsername(fiveDaysAgo, isDeveloper = true))
    assertEquals(0, com.example.data.preferences.ApiConfigStore.getDaysUntilNextUsernameChange(fiveDaysAgo, isDeveloper = true))

    // Changed 16 days ago, regular user -> allowed
    assertTrue(com.example.data.preferences.ApiConfigStore.canChangeUsername(sixteenDaysAgo, isDeveloper = false))
    assertEquals(0, com.example.data.preferences.ApiConfigStore.getDaysUntilNextUsernameChange(sixteenDaysAgo, isDeveloper = false))
  }
}
