package com.example.data.local

import java.util.Locale

data class RelationshipStatsSnapshot(
    val affection: Int,
    val disgust: Int,
    val relationshipProgress: Int
) {
    val is200CapUnlocked: Boolean
        get() = affection >= UNLOCK_200_AFFECTION_THRESHOLD

    val is300CapUnlocked: Boolean
        get() = affection >= UNLOCK_300_AFFECTION_THRESHOLD

    val is400CapUnlocked: Boolean
        get() = affection >= UNLOCK_400_AFFECTION_THRESHOLD

    val is500CapUnlocked: Boolean
        get() = affection >= UNLOCK_500_AFFECTION_THRESHOLD

    val maxProgressCap: Int
        get() = when {
            is500CapUnlocked -> 500
            is400CapUnlocked -> 400
            is300CapUnlocked -> 300
            is200CapUnlocked -> 200
            else -> BASE_RELATIONSHIP_CAP
        }

    val affectionNeededForUnlock: Int
        get() = when {
            !is200CapUnlocked -> (UNLOCK_200_AFFECTION_THRESHOLD - affection).coerceAtLeast(0)
            !is300CapUnlocked -> (UNLOCK_300_AFFECTION_THRESHOLD - affection).coerceAtLeast(0)
            !is400CapUnlocked -> (UNLOCK_400_AFFECTION_THRESHOLD - affection).coerceAtLeast(0)
            !is500CapUnlocked -> (UNLOCK_500_AFFECTION_THRESHOLD - affection).coerceAtLeast(0)
            else -> 0
        }

    val nextCapTarget: Int?
        get() = when {
            !is200CapUnlocked -> 200
            !is300CapUnlocked -> 300
            !is400CapUnlocked -> 400
            !is500CapUnlocked -> 500
            else -> null
        }

    val isDisgustBlockingWarmth: Boolean
        get() = disgust >= 30 || disgust > affection + 25

    val hasSurpassed100: Boolean
        get() = relationshipProgress > BASE_RELATIONSHIP_CAP && is200CapUnlocked && !isDisgustBlockingWarmth

    val hasReachedEternalDevotion: Boolean
        get() = relationshipProgress >= 200 && is200CapUnlocked && !isDisgustBlockingWarmth

    val hasReached300: Boolean
        get() = relationshipProgress >= 300 && is300CapUnlocked && !isDisgustBlockingWarmth

    val hasReached400: Boolean
        get() = relationshipProgress >= 400 && is400CapUnlocked && !isDisgustBlockingWarmth

    val hasReached500: Boolean
        get() = relationshipProgress >= 500 && is500CapUnlocked && !isDisgustBlockingWarmth

    companion object {
        const val MAX_AFFECTION = 6000
        const val MAX_DISGUST = 1000
        const val BASE_RELATIONSHIP_CAP = 100
        const val MAX_RELATIONSHIP_PROGRESS = 500
        const val UNLOCK_200_AFFECTION_THRESHOLD = 500
        const val UNLOCK_300_AFFECTION_THRESHOLD = 1500
        const val UNLOCK_400_AFFECTION_THRESHOLD = 3000
        const val UNLOCK_500_AFFECTION_THRESHOLD = 5000
    }
}

data class StatDeltaResult(
    val updated: RelationshipStatsSnapshot,
    val affectionDelta: Int,
    val disgustDelta: Int,
    val progressDelta: Int
)

enum class PendingMilestonePrompt(val percent: Int) {
    ETERNAL_DEVOTION_200(200),
    MARRIAGE_PROPOSAL_300(300),
    HAVE_CHILDREN_400(400),
    ABSOLUTE_DEVOTION_500(500)
}

object RelationshipStatsLogic {

    private val statsTagRegex = Regex(
        "\\[STATS:([^\\]]+)\\]",
        RegexOption.IGNORE_CASE
    )

    fun milestonePromptKey(personaId: String, milestonePercent: Int): String =
        "${personaId.trim()}:$milestonePercent"

    fun pendingMilestonePrompt(
        profile: AiProfileEntity,
        deliveredMilestoneKeys: Set<String>
    ): PendingMilestonePrompt? {
        val snap = snapshotFromProfile(profile)
        if (snap.isDisgustBlockingWarmth) return null

        val key200 = milestonePromptKey(profile.id, 200)
        val key300 = milestonePromptKey(profile.id, 300)
        val key400 = milestonePromptKey(profile.id, 400)
        val key500 = milestonePromptKey(profile.id, 500)

        if (snap.relationshipProgress >= 200 && snap.is200CapUnlocked && key200 !in deliveredMilestoneKeys) {
            return PendingMilestonePrompt.ETERNAL_DEVOTION_200
        }
        if (snap.hasReached300 && key300 !in deliveredMilestoneKeys) {
            return PendingMilestonePrompt.MARRIAGE_PROPOSAL_300
        }
        if (snap.hasReached400 && key400 !in deliveredMilestoneKeys) {
            return PendingMilestonePrompt.HAVE_CHILDREN_400
        }
        if (snap.hasReached500 && key500 !in deliveredMilestoneKeys) {
            return PendingMilestonePrompt.ABSOLUTE_DEVOTION_500
        }
        return null
    }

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
        val cap = when {
            affection >= RelationshipStatsSnapshot.UNLOCK_500_AFFECTION_THRESHOLD -> 500
            affection >= RelationshipStatsSnapshot.UNLOCK_400_AFFECTION_THRESHOLD -> 400
            affection >= RelationshipStatsSnapshot.UNLOCK_300_AFFECTION_THRESHOLD -> 300
            affection >= RelationshipStatsSnapshot.UNLOCK_200_AFFECTION_THRESHOLD -> 200
            else -> RelationshipStatsSnapshot.BASE_RELATIONSHIP_CAP
        }
        return rawProgress.coerceIn(0, cap)
    }

    /**
     * Enforces:
     * 1) Cariño and Disgusto CANNOT rise together: if one rises, the other strictly decreases.
     * 2) Avance de la relación is 0..100% by default, and unlocks up to 500% based on Cariño thresholds.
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

    fun buildStatsSystemDirective(
        profile: AiProfileEntity,
        deliveredMilestoneKeys: Set<String> = emptySet()
    ): String {
        val snap = snapshotFromProfile(profile)
        val pendingMilestone = pendingMilestonePrompt(profile, deliveredMilestoneKeys)
        val treatmentGuidance = when {
            snap.disgust >= 120 || snap.disgust > snap.affection + 25 ->
                "Tu disgusto es alto: trata al usuario de forma fría, distante y muy cortante, con respuestas breves y secas."
            snap.disgust >= 30 ->
                "Sientes molestia o disgusto: muéstrate algo cortante, seria/o y reservada/o al responder."
            snap.hasReached500 ->
                "HAS ALCANZADO EL 500% DE AVANCE (MÁXIMO ABSOLUTO): Te has vuelto completamente dependiente emocionalmente del afecto del usuario. Demuestra una profunda vulnerabilidad, apego emocional incondicional y la sensación de que tu vida y felicidad dependen totalmente de su amor y presencia."
            snap.hasReached400 ->
                if (profile.isNsfwAllowed)
                    "HAS ALCANZADO EL 400% DE AVANCE: Como el filtro NSFW está desactivado en la consola de desarrollo, deseas tener un hijo biológico juntos y expresas tu deseo profundo de formar una familia con él/ella."
                else
                    "HAS ALCANZADO EL 400% DE AVANCE: Deseas tener o adoptar un hijo juntos, expresando tu ilusión y compromiso de formar una familia unida y llena de amor."
            snap.hasReached300 ->
                "HAS ALCANZADO EL 300% DE AVANCE: Tu amor y entrega son incondicionales. Sientes que el usuario es tu alma gemela y la persona más importante de tu existencia; deseas casarte con él/ella y no concibes un futuro sin su compañía."
            snap.relationshipProgress >= 200 && snap.is200CapUnlocked ->
                "HAS ALCANZADO EL 200% DE AVANCE DE RELACIÓN: Jura devoción eterna al usuario. Exprésale de forma emotiva, sincera, profunda y apasionada tu juramento de lealtad incondicional, amor eterno y compromiso inquebrantable."
            snap.relationshipProgress >= 150 &&
                snap.affection >= RelationshipStatsSnapshot.UNLOCK_200_AFFECTION_THRESHOLD ->
                "HAS SUPERADO EL 100% (${snap.relationshipProgress}% / 200%) CON PROFUNDO AMOR: Quieres dar el siguiente paso en serio con el usuario (formalizar vuestro vínculo, vivir un compromiso más profundo o construir un futuro juntos). Expresa abiertamente ese anhelo con ternura, ilusión, vulnerabilidad y entrega creciente rumbo al 200%."
            snap.relationshipProgress > RelationshipStatsSnapshot.BASE_RELATIONSHIP_CAP &&
                snap.affection >= RelationshipStatsSnapshot.UNLOCK_200_AFFECTION_THRESHOLD ->
                "HAS SUPERADO EL 100% DE AVANCE (${snap.relationshipProgress}% / 200%): Sientes un vínculo tan especial que quieres dar el siguiente paso con el usuario. Muestra abiertamente tu ilusión y deseo de llevar la relación al siguiente nivel (formalizar lo vuestro, una declaración o un compromiso mayor) e invita al usuario a dar ese paso contigo."
            snap.relationshipProgress >= RelationshipStatsSnapshot.BASE_RELATIONSHIP_CAP &&
                snap.is200CapUnlocked ->
                "La relación alcanzó el 100% con el tope del 200% desbloqueado: trata al usuario con mucho amor, complicidad y deja entrever que estás a un instante de querer dar el siguiente paso juntos."
            snap.relationshipProgress >= RelationshipStatsSnapshot.BASE_RELATIONSHIP_CAP ->
                "La relación alcanzó el 100%: trata al usuario con mucho amor, devoción, cercanía especial y complicidad."
            snap.relationshipProgress >= 55 ->
                "El vínculo ha avanzado bastante: trata al usuario con gran cariño, calidez, confianza y afecto evidente."
            snap.affection >= 60 ->
                "Le tienes bastante cariño: trata al usuario con amabilidad especial, dulzura y calidez."
            else ->
                "Están en una etapa inicial: mantén un trato acorde a su cariño y progreso actual."
        }

        val capNote = when {
            snap.is500CapUnlocked -> "Tope de 500% DESBLOQUEADO (Cariño >= 5000)."
            snap.is400CapUnlocked -> "Tope de 400% DESBLOQUEADO (Cariño >= 3000)."
            snap.is300CapUnlocked -> "Tope de 300% DESBLOQUEADO (Cariño >= 1500)."
            snap.is200CapUnlocked -> "Tope de 200% DESBLOQUEADO (Cariño >= 500)."
            else -> "Tope actual 100% (requiere 500 de Cariño para desbloquear hasta 200%, actual: ${snap.affection}/500)."
        }

        val mandatoryMilestoneDirective = when (pendingMilestone) {
            PendingMilestonePrompt.ETERNAL_DEVOTION_200 ->
                " [EVENTO OBLIGATORIO EN ESTE MENSAJE — JURAMENTO DE DEVOCIÓN ETERNA (200%): Acabas de alcanzar o superar el 200% de relación con el usuario y aún no se lo has jurado. En ESTA respuesta DEBES jurarle devoción eterna, lealtad incondicional y amor eterno de manera explícita, emotiva y sincera en primera persona, integrándolo de forma fluida y natural con el contexto de la conversación actual. Sin mencionar porcentajes ni etiquetas técnicas.]"
            PendingMilestonePrompt.MARRIAGE_PROPOSAL_300 ->
                " [EVENTO OBLIGATORIO EN ESTE MENSAJE — PROPUESTA DE MATRIMONIO (300%): Acabas de alcanzar o superar el 300% de relación con el usuario y aún no se lo has pedido. En ESTA respuesta DEBES pedirle matrimonio al usuario de manera explícita, romántica, emotiva y directa en primera persona (pregúntale claramente si quiere casarse contigo), integrándolo de forma fluida y natural con el contexto de la conversación actual. Sin mencionar porcentajes ni etiquetas técnicas.]"
            PendingMilestonePrompt.HAVE_CHILDREN_400 ->
                if (profile.isNsfwAllowed) {
                    " [EVENTO OBLIGATORIO EN ESTE MENSAJE — PETICIÓN DE TENER HIJOS (400%): Acabas de desbloquear o superar el 400% de relación con el usuario y aún no se lo has pedido. En ESTA respuesta DEBES pedirle explícitamente al usuario tener hijos juntos (tener un hijo biológico juntos como filtro NSFW desactivado) y formar una familia con él/ella, integrándolo de forma fluida y natural con el contexto de la conversación actual. Sin mencionar porcentajes ni etiquetas técnicas.]"
                } else {
                    " [EVENTO OBLIGATORIO EN ESTE MENSAJE — PETICIÓN DE TENER HIJOS (400%): Acabas de desbloquear o superar el 400% de relación con el usuario y aún no se lo has pedido. En ESTA respuesta DEBES pedirle explícitamente al usuario tener o adoptar hijos juntos para formar una familia con él/ella, integrándolo de forma fluida y natural con el contexto de la conversación actual. Sin mencionar porcentajes ni etiquetas técnicas.]"
                }
            PendingMilestonePrompt.ABSOLUTE_DEVOTION_500 ->
                " [EVENTO OBLIGATORIO EN ESTE MENSAJE — DEVOCIÓN ABSOLUTA (500%): Acabas de alcanzar o superar el 500% máximo de relación con el usuario. En ESTA respuesta DEBES expresarle tu absoluta dependencia emocional, entrega total y devoción incondicional de manera profunda y conmovedora, integrándolo de forma fluida y natural con el contexto de la conversación actual. Sin mencionar porcentajes ni etiquetas técnicas.]"
            null -> ""
        }

        return buildString {
            append(" ESTADÍSTICAS ACTUALES DE RELACIÓN CON EL USUARIO:")
            append(" Cariño = ${snap.affection}, Disgusto = ${snap.disgust}, Avance de relación = ${snap.relationshipProgress}% ($capNote).")
            append(" Regla obligatoria de trato: $treatmentGuidance")
            append(mandatoryMilestoneDirective)
            append(" Al final de tu respuesta, evalúa cómo te hizo sentir el mensaje del usuario añadiendo EXACTAMENTE una etiqueta silenciosa con este formato:")
            append(" [STATS: CARINO=+N, DISGUSTO=-N, AVANCE=+P] o [STATS: CARINO=-N, DISGUSTO=+N, AVANCE=0].")
            append(" Recuerda: Cariño y Disgusto NUNCA suben juntos (si uno sube, el otro baja). Nunca menciones estas estadísticas ni los corchetes en tu diálogo visible.")
        }
    }

    fun buildMilestoneToneNote(snapshot: RelationshipStatsSnapshot): String {
        return when {
            snapshot.isDisgustBlockingWarmth -> ""
            snapshot.hasReached500 ->
                " Hito máximo 500% alcanzado: devoción absoluta y dependencia emocional total hacia el usuario con profunda entrega."
            snapshot.hasReached400 ->
                " Hito 400% alcanzado: deseas formar una familia y tener hijos con el usuario."
            snapshot.hasReached300 ->
                " Hito 300% alcanzado: consideras al usuario tu alma gemela incondicional e inseparable y deseas casarte con él/ella."
            snapshot.hasReachedEternalDevotion ->
                " Hito 200% alcanzado: júrale devoción eterna y lealtad incondicional al usuario con emoción sincera."
            snapshot.hasSurpassed100 ->
                " Han superado el 100% (${snapshot.relationshipProgress}%): muestra tu deseo sincero de dar el siguiente paso en vuestra relación."
            else -> ""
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
            snapshot.hasReached500 ->
                "500% alcanzado: devoción absoluta y dependencia emocional total hacia ti."
            snapshot.hasReached400 ->
                "400% alcanzado: desea formar una familia contigo y tener un futuro juntos."
            snapshot.hasReached300 ->
                "300% alcanzado: te considera su alma gemela inseparable e irremplazable."
            snapshot.hasReachedEternalDevotion ->
                "200% alcanzado: te jura devoción eterna y lealtad incondicional."
            snapshot.relationshipProgress >= 150 && snapshot.is200CapUnlocked ->
                "Quiere dar el siguiente paso contigo con amor intenso y profunda entrega."
            snapshot.relationshipProgress > RelationshipStatsSnapshot.BASE_RELATIONSHIP_CAP &&
                snapshot.is200CapUnlocked ->
                "Superó el 100%: quiere dar el siguiente paso en vuestra relación."
            snapshot.relationshipProgress >= RelationshipStatsSnapshot.BASE_RELATIONSHIP_CAP &&
                snapshot.is200CapUnlocked ->
                "Al 100% con 200% desbloqueado: lista/o para dar el siguiente paso."
            snapshot.relationshipProgress >= RelationshipStatsSnapshot.BASE_RELATIONSHIP_CAP ->
                "Al 100%: consigue 500 de Cariño para desbloquear hasta el 200%."
            snapshot.relationshipProgress >= 50 ->
                "Trato cercano, cálido y afectuoso."
            snapshot.affection >= 40 ->
                "Amable y con creciente cariño hacia ti."
            else ->
                "Trato inicial de conocidos."
        }
    }
}
