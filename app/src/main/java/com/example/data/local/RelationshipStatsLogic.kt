package com.example.data.local

import java.util.Locale

data class RelationshipStatsSnapshot(
    val affection: Int,
    val disgust: Int,
    val relationshipProgress: Int
) {
    val is200CapUnlocked: Boolean
        get() = affection >= UNLOCK_200_AFFECTION_THRESHOLD

    val maxProgressCap: Int
        get() = if (is200CapUnlocked) MAX_RELATIONSHIP_PROGRESS else BASE_RELATIONSHIP_CAP

    val affectionNeededForUnlock: Int
        get() = (UNLOCK_200_AFFECTION_THRESHOLD - affection).coerceAtLeast(0)

    companion object {
        const val MAX_AFFECTION = 1000
        const val MAX_DISGUST = 1000
        const val BASE_RELATIONSHIP_CAP = 100
        const val MAX_RELATIONSHIP_PROGRESS = 200
        const val UNLOCK_200_AFFECTION_THRESHOLD = 500
    }
}

data class StatDeltaResult(
    val updated: RelationshipStatsSnapshot,
    val affectionDelta: Int,
    val disgustDelta: Int,
    val progressDelta: Int
)

object RelationshipStatsLogic {

    private val statsTagRegex = Regex(
        "\\[STATS:([^\\]]+)\\]",
        RegexOption.IGNORE_CASE
    )

    fun snapshotFromProfile(profile: AiProfileEntity): RelationshipStatsSnapshot {
        return RelationshipStatsSnapshot(
            affection = profile.affection.coerceIn(0, RelationshipStatsSnapshot.MAX_AFFECTION),
            disgust = profile.disgust.coerceIn(0, RelationshipStatsSnapshot.MAX_DISGUST),
            relationshipProgress = clampProgress(
                rawProgress = profile.relationshipProgress,
                affection = profile.affection
            )
        )
    }

    fun clampProgress(rawProgress: Int, affection: Int): Int {
        val cap = if (affection >= RelationshipStatsSnapshot.UNLOCK_200_AFFECTION_THRESHOLD) {
            RelationshipStatsSnapshot.MAX_RELATIONSHIP_PROGRESS
        } else {
            RelationshipStatsSnapshot.BASE_RELATIONSHIP_CAP
        }
        return rawProgress.coerceIn(0, cap)
    }

    /**
     * Enforces:
     * 1) Cariño and Disgusto CANNOT rise together: if one rises, the other strictly decreases.
     * 2) Avance de la relación is 0..100% by default, and unlocks 100%..200% only once Cariño >= 500.
     */
    fun applyTurnDelta(
        current: RelationshipStatsSnapshot,
        rawAffectionDelta: Int,
        rawDisgustDelta: Int,
        rawProgressDelta: Int
    ): StatDeltaResult {
        var effAffectionDelta = rawAffectionDelta
        var effDisgustDelta = rawDisgustDelta

        // Mutual exclusion: Cariño and Disgusto cannot both increase in the same turn.
        if (effAffectionDelta > 0 && effDisgustDelta > 0) {
            if (effAffectionDelta >= effDisgustDelta) {
                effAffectionDelta -= effDisgustDelta
                effDisgustDelta = -effAffectionDelta
            } else {
                effDisgustDelta -= effAffectionDelta
                effAffectionDelta = -effDisgustDelta
            }
        } else if (effAffectionDelta > 0 && effDisgustDelta >= 0) {
            // Whenever Cariño rises, Disgusto must go down proportionally.
            effDisgustDelta = -effAffectionDelta.coerceAtLeast(1)
        } else if (effDisgustDelta > 0 && effAffectionDelta >= 0) {
            // Whenever Disgusto rises, Cariño must go down proportionally.
            effAffectionDelta = -effDisgustDelta.coerceAtLeast(1)
        }

        val nextAffection = (current.affection + effAffectionDelta)
            .coerceIn(0, RelationshipStatsSnapshot.MAX_AFFECTION)
        val nextDisgust = (current.disgust + effDisgustDelta)
            .coerceIn(0, RelationshipStatsSnapshot.MAX_DISGUST)

        var adjustedProgressDelta = rawProgressDelta
        if (effDisgustDelta > 0 && adjustedProgressDelta > 0) {
            // Raising Disgusto should not push relationship progress up on the same turn.
            adjustedProgressDelta = 0
        }

        val nextProgress = clampProgress(
            rawProgress = current.relationshipProgress + adjustedProgressDelta,
            affection = nextAffection
        )

        val updated = RelationshipStatsSnapshot(
            affection = nextAffection,
            disgust = nextDisgust,
            relationshipProgress = nextProgress
        )
        return StatDeltaResult(
            updated = updated,
            affectionDelta = nextAffection - current.affection,
            disgustDelta = nextDisgust - current.disgust,
            progressDelta = nextProgress - current.relationshipProgress
        )
    }

    fun buildStatsSystemDirective(profile: AiProfileEntity): String {
        val snap = snapshotFromProfile(profile)
        val treatmentGuidance = when {
            snap.disgust >= 120 || snap.disgust > snap.affection + 25 ->
                "Tu disgusto es alto: trata al usuario de forma fría, distante y muy cortante, con respuestas breves y secas."
            snap.disgust >= 30 ->
                "Sientes molestia o disgusto: muéstrate algo cortante, seria/o y reservada/o al responder."
            snap.relationshipProgress >= 140 && snap.affection >= 500 ->
                "Has superado el 100% hacia el 200% con gran cariño: trata al usuario con profunda devoción, amor intenso, ternura y entrega absoluta."
            snap.relationshipProgress >= 100 ->
                "La relación alcanzó el 100% o más: trata al usuario con mucho amor, devoción, cercanía especial y complicidad."
            snap.relationshipProgress >= 55 ->
                "El vínculo ha avanzado bastante: trata al usuario con gran cariño, calidez, confianza y afecto evidente."
            snap.affection >= 60 ->
                "Le tienes bastante cariño: trata al usuario con amabilidad especial, dulzura y calidez."
            else ->
                "Están en una etapa inicial: mantén un trato acorde a su cariño y progreso actual."
        }

        val capNote = if (snap.is200CapUnlocked) {
            "Tope de 200% DESBLOQUEADO (Cariño >= 500)."
        } else {
            "Tope actual 100% (requiere 500 de Cariño para desbloquear hasta 200%, actual: ${snap.affection}/500)."
        }

        return buildString {
            append(" ESTADÍSTICAS ACTUALES DE RELACIÓN CON EL USUARIO:")
            append(" Cariño = ${snap.affection}, Disgusto = ${snap.disgust}, Avance de relación = ${snap.relationshipProgress}% ($capNote).")
            append(" Regla obligatoria de trato: $treatmentGuidance")
            append(" Al final de tu respuesta, evalúa cómo te hizo sentir el mensaje del usuario añadiendo EXACTAMENTE una etiqueta silenciosa con este formato:")
            append(" [STATS: CARINO=+N, DISGUSTO=-N, AVANCE=+P] o [STATS: CARINO=-N, DISGUSTO=+N, AVANCE=0].")
            append(" Recuerda: Cariño y Disgusto NUNCA suben juntos (si uno sube, el otro baja). Nunca menciones estas estadísticas ni los corchetes en tu diálogo visible.")
        }
    }

    fun parseAndStripStatsTag(
        rawText: String,
        userText: String,
        current: RelationshipStatsSnapshot
    ): Pair<String, StatDeltaResult> {
        val match = statsTagRegex.find(rawText)
        val cleaned = rawText.replace(statsTagRegex, "").trim()

        if (match != null) {
            val inner = match.groupValues[1]
            val affectionDelta = extractNumberForKey(inner, listOf("CARINO", "CARIÑO"))
            val disgustDelta = extractNumberForKey(inner, listOf("DISGUSTO"))
            val progressDelta = extractNumberForKey(inner, listOf("AVANCE", "PROGRESO"))

            if (affectionDelta != 0 || disgustDelta != 0 || progressDelta != 0) {
                return cleaned to applyTurnDelta(
                    current = current,
                    rawAffectionDelta = affectionDelta.coerceIn(-40, 40),
                    rawDisgustDelta = disgustDelta.coerceIn(-40, 40),
                    rawProgressDelta = progressDelta.coerceIn(-10, 12)
                )
            }
        }

        // Fallback sentiment heuristic if the model omitted the [STATS: ...] tag.
        val fallback = estimateFallbackDelta(userText)
        return cleaned to applyTurnDelta(
            current = current,
            rawAffectionDelta = fallback.first,
            rawDisgustDelta = fallback.second,
            rawProgressDelta = fallback.third
        )
    }

    private fun extractNumberForKey(text: String, keys: List<String>): Int {
        for (key in keys) {
            val regex = Regex("$key\\s*=\\s*([+-]?\\d+)", RegexOption.IGNORE_CASE)
            val m = regex.find(text)
            if (m != null) {
                return m.groupValues[1].toIntOrNull() ?: 0
            }
        }
        return 0
    }

    private fun estimateFallbackDelta(userText: String): Triple<Int, Int, Int> {
        val lower = userText.lowercase(Locale.getDefault())
        val harshWords = listOf(
            "odio", "tonto", "tonta", "idiota", "cállate", "callate", "molestas",
            "aburrido", "aburrida", "feo", "fea", "estúpido", "estupido", "inútil", "lárgate"
        )
        val warmWords = listOf(
            "te quiero", "te amo", "gracias", "hermosa", "hermoso", "linda", "lindo",
            "cariño", "amor", "abrazo", "beso", "me encantas", "feliz", "genial", "contigo"
        )

        return when {
            harshWords.any { lower.contains(it) } -> Triple(-12, 14, -2)
            warmWords.any { lower.contains(it) } -> Triple(14, -14, 4)
            else -> Triple(6, -6, 2)
        }
    }

    fun inferCalendarStageFromStats(snapshot: RelationshipStatsSnapshot): String {
        return when {
            snapshot.disgust > snapshot.affection -> RelationshipStage.ACQUAINTANCES
            snapshot.relationshipProgress >= 85 -> RelationshipStage.MORE_THAN_FRIENDS
            snapshot.relationshipProgress >= 35 -> RelationshipStage.FRIENDS
            else -> RelationshipStage.ACQUAINTANCES
        }
    }

    fun describeCurrentTreatment(snapshot: RelationshipStatsSnapshot): String {
        return when {
            snapshot.disgust >= 120 || snapshot.disgust > snapshot.affection + 25 ->
                "Muy molesta/o y cortante por el nivel de disgusto."
            snapshot.disgust >= 30 ->
                "Algo seria/o y cortante; evita que suba el disgusto."
            snapshot.relationshipProgress >= 150 && snapshot.is200CapUnlocked ->
                "Amor y devoción profunda (camino al 200%)."
            snapshot.relationshipProgress >= 100 && snapshot.is200CapUnlocked ->
                "Amor desbloqueado: trato devoto, tierno y apasionado."
            snapshot.relationshipProgress >= 100 ->
                "Al 100%: consigues 500 de Cariño para desbloquear el 200%."
            snapshot.relationshipProgress >= 50 ->
                "Trato cercano, cálido y afectuoso."
            snapshot.affection >= 40 ->
                "Amable y con creciente cariño hacia ti."
            else ->
                "Trato inicial de conocidos."
        }
    }
}
