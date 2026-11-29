package com.example

import com.example.data.local.ForumPost
import com.example.data.local.ProfileSearchMatcher
import com.example.data.local.UserProfileModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ProfileSearchMatcherTest {

    @Test
    fun matches_displayNameAndUsername_caseAndAccentInsensitive() {
        val profile = UserProfileModel(
            userId = "u1",
            displayName = "Lucía Gómez",
            username = "luci_dev"
        )

        assertTrue(ProfileSearchMatcher.matches(profile, "lucia"))
        assertTrue(ProfileSearchMatcher.matches(profile, "GÓMEZ"))
        assertTrue(ProfileSearchMatcher.matches(profile, "luci_dev"))
        assertTrue(ProfileSearchMatcher.matches(profile, "@LUCI"))
        assertFalse(ProfileSearchMatcher.matches(profile, "carlos"))
    }

    @Test
    fun matches_effectiveHandleWhenUsernameBlank() {
        val profile = UserProfileModel(
            userId = "u2",
            displayName = "Alex",
            username = "",
            email = "alex_star@gmail.com"
        )

        assertTrue(ProfileSearchMatcher.matches(profile, "@alex_star"))
        assertTrue(ProfileSearchMatcher.matches(profile, "alex_star"))
    }

    @Test
    fun filterAndSort_ranksExactAndPrefixAboveSubstring() {
        val exact = UserProfileModel(userId = "1", displayName = "Yume", username = "yume", followersCount = 1)
        val prefix = UserProfileModel(userId = "2", displayName = "YumeChat Oficial", username = "yume_bot", followersCount = 100)
        val contains = UserProfileModel(userId = "3", displayName = "Club de Yume", username = "club", followersCount = 500)

        val results = ProfileSearchMatcher.filterAndSort(
            profiles = listOf(contains, prefix, exact),
            rawQuery = "@yume"
        )

        assertEquals(listOf("1", "2", "3"), results.map { it.userId })
    }

    @Test
    fun mergeKnownProfiles_mergesDirectoryAuthorsPostsAndCurrentUserWithoutDuplicates() {
        val dir = listOf(
            UserProfileModel(userId = "u1", displayName = "Ana", username = "ana_ok", followersCount = 10)
        )
        val authors = mapOf(
            "u1" to UserProfileModel(userId = "u1", displayName = "Ana Old", username = "ana_old"),
            "u2" to UserProfileModel(userId = "u2", displayName = "Bruno", username = "bruno99")
        )
        val posts = listOf(
            ForumPost(id = "p1", authorId = "u3", authorName = "Carla", authorUsername = "@carla_art")
        )

        val merged = ProfileSearchMatcher.mergeKnownProfiles(
            directoryProfiles = dir,
            authorProfiles = authors,
            posts = posts,
            currentUserId = "me",
            currentUserName = "Mi Nombre",
            currentUserUsername = "mi_user"
        )

        val byId = merged.associateBy { it.userId }
        assertEquals(4, byId.size)
        // Directory entry preserved over stale author snapshot
        assertEquals("Ana", byId["u1"]?.displayName)
        assertEquals("bruno99", byId["u2"]?.username)
        assertEquals("carla_art", byId["u3"]?.username)
        assertEquals("mi_user", byId["me"]?.username)
    }
}
