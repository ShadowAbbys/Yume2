package com.example.data.local

import androidx.annotation.StringRes
import com.example.R

data class AffectionAchievement(
    val id: String,
    val percentage: Int,
    val requiredAffection: Int,
    @StringRes val titleRes: Int,
    @StringRes val descriptionRes: Int,
    @StringRes val requirementRes: Int
)

object ProfileAchievements {

    const val ID_100 = "100"
    const val ID_200 = "200"
    const val ID_300 = "300"
    const val ID_400 = "400"
    const val ID_500 = "500"

    val all: List<AffectionAchievement> = listOf(
        AffectionAchievement(
            id = ID_100,
            percentage = 100,
            requiredAffection = 0,
            titleRes = R.string.achievement_100_title,
            descriptionRes = R.string.achievement_100_desc,
            requirementRes = R.string.achievement_100_req
        ),
        AffectionAchievement(
            id = ID_200,
            percentage = 200,
            requiredAffection = RelationshipStatsSnapshot.UNLOCK_200_AFFECTION_THRESHOLD,
            titleRes = R.string.achievement_200_title,
            descriptionRes = R.string.achievement_200_desc,
            requirementRes = R.string.achievement_200_req
        ),
        AffectionAchievement(
            id = ID_300,
            percentage = 300,
            requiredAffection = RelationshipStatsSnapshot.UNLOCK_300_AFFECTION_THRESHOLD,
            titleRes = R.string.achievement_300_title,
            descriptionRes = R.string.achievement_300_desc,
            requirementRes = R.string.achievement_300_req
        ),
        AffectionAchievement(
            id = ID_400,
            percentage = 400,
            requiredAffection = RelationshipStatsSnapshot.UNLOCK_400_AFFECTION_THRESHOLD,
            titleRes = R.string.achievement_400_title,
            descriptionRes = R.string.achievement_400_desc,
            requirementRes = R.string.achievement_400_req
        ),
        AffectionAchievement(
            id = ID_500,
            percentage = 500,
            requiredAffection = RelationshipStatsSnapshot.UNLOCK_500_AFFECTION_THRESHOLD,
            titleRes = R.string.achievement_500_title,
            descriptionRes = R.string.achievement_500_desc,
            requirementRes = R.string.achievement_500_req
        )
    )

    private val orderedIds: List<String> = all.map { it.id }
    private val validIdSet: Set<String> = orderedIds.toSet()

    fun normalizeIds(raw: Iterable<String>): List<String> {
        val cleaned = raw.map { it.trim() }.filter { it in validIdSet }.toSet()
        return orderedIds.filter { it in cleaned }
    }

    fun evaluateEarnedIds(snapshot: RelationshipStatsSnapshot): Set<String> {
        if (snapshot.isDisgustBlockingWarmth) return emptySet()
        val earned = linkedSetOf<String>()
        if (snapshot.relationshipProgress >= RelationshipStatsSnapshot.BASE_RELATIONSHIP_CAP ||
            snapshot.is200CapUnlocked
        ) {
            earned.add(ID_100)
        }
        if (snapshot.is200CapUnlocked || snapshot.hasReachedEternalDevotion) {
            earned.add(ID_200)
        }
        if (snapshot.is300CapUnlocked || snapshot.hasReached300) {
            earned.add(ID_300)
        }
        if (snapshot.is400CapUnlocked || snapshot.hasReached400) {
            earned.add(ID_400)
        }
        if (snapshot.is500CapUnlocked || snapshot.hasReached500) {
            earned.add(ID_500)
        }
        return earned
    }

    fun evaluateEarnedIds(profiles: List<AiProfileEntity>): List<String> {
        val earned = linkedSetOf<String>()
        profiles.forEach { profile ->
            val snapshot = RelationshipStatsLogic.snapshotFromProfile(profile)
            earned.addAll(evaluateEarnedIds(snapshot))
        }
        return normalizeIds(earned)
    }
}
