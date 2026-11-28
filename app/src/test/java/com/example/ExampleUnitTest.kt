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
}
