package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

  @Test
  fun `milestone strings format successfully without IllegalFormatFlagsException`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertEquals("YumeChat", appName)

    val s200 = context.getString(R.string.stats_milestone_200_desc, "Yume")
    assert(s200.contains("200%"))
    assert(s200.contains("Yume"))

    val s300 = context.getString(R.string.stats_milestone_300_desc, "Yume")
    assert(s300.contains("300%"))
    assert(s300.contains("Yume"))

    val s400 = context.getString(R.string.stats_milestone_400_desc, "Yume")
    assert(s400.contains("400%"))
    assert(s400.contains("Yume"))

    val s500 = context.getString(R.string.stats_milestone_500_desc, "Yume")
    assert(s500.contains("500%"))
    assert(s500.contains("Yume"))

    val b300 = context.getString(R.string.chat_milestone_300_banner, "Yume")
    assert(b300.contains("300%"))

    val b400 = context.getString(R.string.chat_milestone_400_banner, "Yume")
    assert(b400.contains("400%"))

    val b500 = context.getString(R.string.chat_milestone_500_banner, "Yume")
    assert(b500.contains("500%"))
  }

  @Test
  fun `affection tiers unlock progressively from 100 to 500`() {
    val base = com.example.data.local.AiProfileEntity(
      id = "yume",
      name = "Yume",
      tagline = "Your AI companion",
      personality = "Sweet",
      behaviorInstructions = "",
      relationshipProgress = 50,
      affection = 0
    )

    val snapBase = com.example.data.local.RelationshipStatsLogic.snapshotFromProfile(base)
    assertEquals(100, snapBase.maxProgressCap)
    assert(!snapBase.is200CapUnlocked)
    assert(!snapBase.is300CapUnlocked)
    assert(!snapBase.is400CapUnlocked)
    assert(!snapBase.is500CapUnlocked)

    // Unlocking 200% at 500 cariño
    val p200 = base.copy(affection = 500, relationshipProgress = 200)
    val snap200 = com.example.data.local.RelationshipStatsLogic.snapshotFromProfile(p200)
    assertEquals(200, snap200.maxProgressCap)
    assert(snap200.is200CapUnlocked)
    assert(!snap200.is300CapUnlocked)

    // Unlocking 300% at 1500 cariño
    val p300 = base.copy(affection = 1500, relationshipProgress = 300)
    val snap300 = com.example.data.local.RelationshipStatsLogic.snapshotFromProfile(p300)
    assertEquals(300, snap300.maxProgressCap)
    assert(snap300.is300CapUnlocked)
    assert(!snap300.is400CapUnlocked)

    // Unlocking 400% at 3000 cariño
    val p400 = base.copy(affection = 3000, relationshipProgress = 400)
    val snap400 = com.example.data.local.RelationshipStatsLogic.snapshotFromProfile(p400)
    assertEquals(400, snap400.maxProgressCap)
    assert(snap400.is400CapUnlocked)
    assert(!snap400.is500CapUnlocked)

    // Unlocking 500% at 5000 cariño
    val p500 = base.copy(affection = 5000, relationshipProgress = 500)
    val snap500 = com.example.data.local.RelationshipStatsLogic.snapshotFromProfile(p500)
    assertEquals(500, snap500.maxProgressCap)
    assert(snap500.is500CapUnlocked)
    assert(snap500.hasReached500)
  }
}
