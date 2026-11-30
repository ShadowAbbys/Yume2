package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface ChatDao {
    // --- Conversations ---
    @Query("SELECT * FROM conversations ORDER BY updatedAt DESC")
    fun observeConversations(): Flow<List<ConversationEntity>>

    @Query("SELECT * FROM conversations WHERE id = :conversationId LIMIT 1")
    fun observeConversation(conversationId: Long): Flow<ConversationEntity?>

    @Query("SELECT * FROM conversations WHERE id = :conversationId LIMIT 1")
    suspend fun getConversation(conversationId: Long): ConversationEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertConversation(conversation: ConversationEntity): Long

    @Update
    suspend fun updateConversation(conversation: ConversationEntity)

    @Query(
        "UPDATE conversations SET personaName = :displayName, personaTagline = :tagline, " +
            "title = CASE WHEN title = :previousName OR title = :previousDisplayName THEN :displayName ELSE title END " +
            "WHERE personaId = :personaId AND isGroup = 0"
    )
    suspend fun syncConversationsForProfile(
        personaId: String,
        previousName: String,
        previousDisplayName: String,
        displayName: String,
        tagline: String
    )

    @Query(
        "UPDATE conversations SET personaName = :displayName, " +
            "title = CASE WHEN title = :baseName OR title = :previousDisplayName THEN :displayName ELSE title END " +
            "WHERE personaId = :personaId AND isGroup = 0"
    )
    suspend fun syncConversationNicknames(
        personaId: String,
        baseName: String,
        previousDisplayName: String,
        displayName: String
    )

    @Query("DELETE FROM conversations WHERE id = :conversationId")
    suspend fun deleteConversationById(conversationId: Long)

    // --- Messages ---
    @Query("SELECT * FROM messages WHERE conversationId = :conversationId ORDER BY timestamp ASC, id ASC")
    fun observeMessages(conversationId: Long): Flow<List<MessageEntity>>

    @Query("SELECT * FROM messages WHERE conversationId = :conversationId ORDER BY timestamp ASC, id ASC")
    suspend fun getMessagesOnce(conversationId: Long): List<MessageEntity>

    @Query("SELECT * FROM messages WHERE id = :messageId LIMIT 1")
    suspend fun getMessageById(messageId: Long): MessageEntity?

    @Query(
        """
        SELECT m.*, 
               c.title AS conversationTitle, 
               COALESCE(m.senderPersonaId, c.personaId) AS personaId, 
               COALESCE(NULLIF(TRIM(p.nickname), ''), p.name, c.personaName) AS personaName,
               p.avatarType AS personaAvatarType,
               p.avatarPath AS personaAvatarPath,
               c.isOfflineOnly AS isOfflineOnly
        FROM messages m
        INNER JOIN conversations c ON m.conversationId = c.id
        LEFT JOIN ai_profiles p ON COALESCE(m.senderPersonaId, c.personaId) = p.id
        WHERE m.role = 'user'
        ORDER BY m.timestamp DESC, m.id DESC
        """
    )
    fun observeAllHistoryMessages(): Flow<List<HistoryMessageItem>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMessage(message: MessageEntity): Long

    @Query("UPDATE messages SET content = :newContent, isEdited = 1 WHERE id = :messageId")
    suspend fun updateMessageContent(messageId: Long, newContent: String)

    @Query(
        """
        DELETE FROM messages 
        WHERE conversationId = :conversationId 
          AND (timestamp > :targetTimestamp OR (timestamp = :targetTimestamp AND id > :targetId))
        """
    )
    suspend fun deleteMessagesAfter(
        conversationId: Long,
        targetTimestamp: Long,
        targetId: Long
    )

    @Query("DELETE FROM messages WHERE conversationId = :conversationId")
    suspend fun deleteMessagesForConversation(conversationId: Long)

    @Query("DELETE FROM messages WHERE id = :messageId")
    suspend fun deleteMessageById(messageId: Long)

    // --- AI Profiles ---
    @Query("SELECT * FROM ai_profiles ORDER BY isBuiltIn DESC, updatedAt DESC")
    fun observeAiProfiles(): Flow<List<AiProfileEntity>>

    @Query("SELECT * FROM ai_profiles WHERE id = :profileId LIMIT 1")
    fun observeAiProfile(profileId: String): Flow<AiProfileEntity?>

    @Query("SELECT * FROM ai_profiles WHERE id = :profileId LIMIT 1")
    suspend fun getAiProfile(profileId: String): AiProfileEntity?

    @Query("SELECT COUNT(*) FROM ai_profiles")
    suspend fun getAiProfileCount(): Int

    @Upsert
    suspend fun insertAiProfile(profile: AiProfileEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAiProfilesIfMissing(profiles: List<AiProfileEntity>)

    @Query("DELETE FROM ai_profiles WHERE id = :profileId AND isBuiltIn = 0")
    suspend fun deleteCustomAiProfile(profileId: String)

    @Query("DELETE FROM ai_profiles WHERE id = :profileId")
    suspend fun deleteAiProfileById(profileId: String)

    @Query("DELETE FROM conversations WHERE personaId = :personaId AND isGroup = 0")
    suspend fun deleteSingleConversationsForPersona(personaId: String)

    @Query("DELETE FROM ai_macros WHERE personaId = :personaId AND isGlobal = 0")
    suspend fun deleteMacrosForPersona(personaId: String)

    @Query("UPDATE ai_profiles SET nickname = :nickname, updatedAt = :updatedAt WHERE id = :profileId")
    suspend fun updateAiNickname(profileId: String, nickname: String, updatedAt: Long)

    @Query("SELECT * FROM conversations WHERE personaId = :personaId AND isGroup = 0 AND isVisualNovel = 0 AND isOfflineOnly = :isOfflineOnly ORDER BY updatedAt DESC LIMIT 1")
    suspend fun getLatestConversationForPersona(
        personaId: String,
        isOfflineOnly: Boolean = false
    ): ConversationEntity?

    @Query("SELECT * FROM conversations WHERE personaId = :personaId AND isVisualNovel = 1 AND isOfflineOnly = :isOfflineOnly ORDER BY updatedAt DESC LIMIT 1")
    suspend fun getLatestVisualNovelForPersona(
        personaId: String,
        isOfflineOnly: Boolean = false
    ): ConversationEntity?

    @Query("SELECT * FROM conversations WHERE isGroup = 0 AND isVisualNovel = 0 ORDER BY updatedAt DESC, id DESC")
    suspend fun getSingleConversationsOnce(): List<ConversationEntity>

    @Query(
        """
        SELECT
            CASE
                WHEN m.senderPersonaId IS NOT NULL AND TRIM(m.senderPersonaId) != '' THEN m.senderPersonaId
                ELSE c.personaId
            END AS personaId,
            COUNT(*) AS messageCount,
            MAX(m.timestamp) AS lastUsedAt
        FROM messages m
        INNER JOIN conversations c ON m.conversationId = c.id
        WHERE m.role IN ('user', 'assistant')
          AND (
              (m.senderPersonaId IS NOT NULL AND TRIM(m.senderPersonaId) != '')
              OR (c.isGroup = 0 AND TRIM(c.personaId) != '')
          )
        GROUP BY
            CASE
                WHEN m.senderPersonaId IS NOT NULL AND TRIM(m.senderPersonaId) != '' THEN m.senderPersonaId
                ELSE c.personaId
            END
        ORDER BY messageCount DESC, lastUsedAt DESC
        """
    )
    suspend fun getPersonaMessageUsageCounts(): List<PersonaUsageCount>

    @Query("UPDATE messages SET conversationId = :toConversationId WHERE conversationId = :fromConversationId")
    suspend fun moveMessagesToConversation(fromConversationId: Long, toConversationId: Long)

    @Query(
        "UPDATE messages SET statAffectionDelta = :affectionDelta, statDisgustDelta = :disgustDelta, " +
            "statProgressDelta = :progressDelta, hasStatDelta = 1 WHERE id = :messageId"
    )
    suspend fun updateMessageStatDeltas(
        messageId: Long,
        affectionDelta: Int,
        disgustDelta: Int,
        progressDelta: Int
    )

    // --- AI Notification Macros ---
    @Query("SELECT * FROM ai_macros WHERE personaId = :personaId ORDER BY createdAt DESC, id DESC")
    fun observeMacrosForPersona(personaId: String): Flow<List<AiMacroEntity>>

    @Query("SELECT * FROM ai_macros ORDER BY createdAt DESC, id DESC")
    fun observeAllMacros(): Flow<List<AiMacroEntity>>

    @Query("SELECT * FROM ai_macros ORDER BY createdAt DESC, id DESC")
    suspend fun getAllMacrosOnce(): List<AiMacroEntity>

    @Query("SELECT * FROM ai_macros WHERE isEnabled = 1")
    suspend fun getEnabledMacros(): List<AiMacroEntity>

    @Query("SELECT * FROM ai_macros WHERE id = :macroId LIMIT 1")
    suspend fun getMacroById(macroId: Long): AiMacroEntity?

    @Query("SELECT personaId FROM conversations WHERE isGroup = 0 AND isVisualNovel = 0 ORDER BY updatedAt DESC, id DESC LIMIT 1")
    suspend fun getLatestSingleConversationPersonaId(): String?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMacro(macro: AiMacroEntity): Long

    @Update
    suspend fun updateMacro(macro: AiMacroEntity)

    @Query("UPDATE ai_macros SET isEnabled = :enabled WHERE id = :macroId")
    suspend fun setMacroEnabled(macroId: Long, enabled: Boolean)

    @Query("UPDATE ai_macros SET category = :category WHERE id = :macroId")
    suspend fun updateMacroCategory(macroId: Long, category: String)

    @Query("UPDATE ai_macros SET category = :newCategory WHERE category = :oldCategory")
    suspend fun renameMacroCategory(oldCategory: String, newCategory: String)

    @Query("UPDATE ai_macros SET category = 'General' WHERE category = :oldCategory")
    suspend fun resetMacroCategoryToGeneral(oldCategory: String)

    @Query("UPDATE ai_macros SET lastTriggeredAt = :timestamp WHERE id = :macroId")
    suspend fun updateMacroLastTriggered(macroId: Long, timestamp: Long)

    @Query("DELETE FROM ai_macros WHERE id = :macroId")
    suspend fun deleteMacroById(macroId: Long)

    // --- Relationship Stage & Calendar Events ---
    @Query("UPDATE ai_profiles SET relationshipStage = :stage, updatedAt = :updatedAt WHERE id = :personaId")
    suspend fun updateAiRelationshipStage(
        personaId: String,
        stage: String,
        updatedAt: Long = System.currentTimeMillis()
    )

    @Query("SELECT * FROM calendar_events ORDER BY dateKey DESC, createdAt DESC, id DESC")
    fun observeAllCalendarEvents(): Flow<List<CalendarEventEntity>>

    @Query("SELECT * FROM calendar_events WHERE personaId = :personaId ORDER BY dateKey DESC, createdAt DESC, id DESC")
    fun observeCalendarEventsForPersona(personaId: String): Flow<List<CalendarEventEntity>>

    @Query("SELECT * FROM calendar_events WHERE personaId = :personaId ORDER BY dateKey DESC, createdAt DESC, id DESC")
    suspend fun getCalendarEventsForPersonaOnce(personaId: String): List<CalendarEventEntity>

    @Query("SELECT * FROM calendar_events WHERE personaId = :personaId AND dateKey = :dateKey ORDER BY createdAt DESC, id DESC")
    suspend fun getCalendarEventsForDateOnce(personaId: String, dateKey: String): List<CalendarEventEntity>

    @Query("SELECT * FROM calendar_events WHERE id = :eventId LIMIT 1")
    suspend fun getCalendarEventById(eventId: Long): CalendarEventEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCalendarEvent(event: CalendarEventEntity): Long

    @Update
    suspend fun updateCalendarEvent(event: CalendarEventEntity)

    @Query("DELETE FROM calendar_events WHERE id = :eventId")
    suspend fun deleteCalendarEventById(eventId: Long)

    @Query(
        "UPDATE ai_profiles SET affection = :affection, disgust = :disgust, " +
            "relationshipProgress = :relationshipProgress, relationshipStage = :stage, updatedAt = :updatedAt " +
            "WHERE id = :personaId"
    )
    suspend fun updateAiRelationshipStats(
        personaId: String,
        affection: Int,
        disgust: Int,
        relationshipProgress: Int,
        stage: String,
        updatedAt: Long = System.currentTimeMillis()
    )

    @Query(
        "UPDATE ai_profiles SET affection = :affection, disgust = :disgust, " +
            "relationshipProgress = :relationshipProgress, relationshipStage = :stage, " +
            "botUserPerception = :botUserPerception, isNsfwAllowed = :isNsfwAllowed, tagline = :tagline, " +
            "personality = :personality, behaviorInstructions = :behaviorInstructions, " +
            "updatedAt = :updatedAt WHERE id = :personaId"
    )
    suspend fun updateAiDeveloperConsole(
        personaId: String,
        affection: Int,
        disgust: Int,
        relationshipProgress: Int,
        stage: String,
        botUserPerception: String,
        isNsfwAllowed: Boolean,
        tagline: String,
        personality: String,
        behaviorInstructions: String,
        updatedAt: Long = System.currentTimeMillis()
    )

    // --- User Canvas Notebook ---
    @Query("SELECT * FROM user_notebook_pages ORDER BY pageOrder ASC, id ASC")
    fun observeUserNotebookPages(): Flow<List<UserNotebookPageEntity>>

    @Query("SELECT * FROM user_notebook_pages ORDER BY pageOrder ASC, id ASC")
    suspend fun getUserNotebookPagesOnce(): List<UserNotebookPageEntity>

    @Query("SELECT * FROM user_notebook_pages WHERE id = :pageId LIMIT 1")
    suspend fun getUserNotebookPage(pageId: Long): UserNotebookPageEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertUserNotebookPage(page: UserNotebookPageEntity): Long

    @Update
    suspend fun updateUserNotebookPage(page: UserNotebookPageEntity)

    @Query("DELETE FROM user_notebook_pages WHERE id = :pageId")
    suspend fun deleteUserNotebookPageById(pageId: Long)

    // --- AI Personal Diaries (1 page per day per AI) ---
    @Query("SELECT * FROM ai_diary_pages ORDER BY dateKey ASC, pageNumber ASC, id ASC")
    fun observeAllAiDiaryPages(): Flow<List<AiDiaryPageEntity>>

    @Query("SELECT * FROM ai_diary_pages WHERE personaId = :personaId ORDER BY dateKey ASC, pageNumber ASC, id ASC")
    fun observeAiDiaryPagesForPersona(personaId: String): Flow<List<AiDiaryPageEntity>>

    @Query("SELECT * FROM ai_diary_pages WHERE personaId = :personaId ORDER BY dateKey ASC, pageNumber ASC, id ASC")
    suspend fun getAiDiaryPagesForPersonaOnce(personaId: String): List<AiDiaryPageEntity>

    @Query("SELECT * FROM ai_diary_pages WHERE personaId = :personaId AND dateKey = :dateKey LIMIT 1")
    suspend fun getAiDiaryPageByDateOnce(personaId: String, dateKey: String): AiDiaryPageEntity?

    @Query("SELECT * FROM ai_diary_pages WHERE personaId = :personaId AND isOriginPage = 1 LIMIT 1")
    suspend fun getOriginDiaryPageOnce(personaId: String): AiDiaryPageEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAiDiaryPage(page: AiDiaryPageEntity): Long

    @Update
    suspend fun updateAiDiaryPage(page: AiDiaryPageEntity)

    @Query("SELECT * FROM conversations ORDER BY createdAt ASC, id ASC")
    suspend fun getAllConversationsOrderedOnce(): List<ConversationEntity>

    // --- Virtual Home Companions ---
    @Query("SELECT * FROM virtual_home_companions ORDER BY updatedAt DESC")
    fun observeAllVirtualHomeCompanions(): Flow<List<VirtualHomeCompanionEntity>>

    @Query("SELECT * FROM virtual_home_companions WHERE personaId = :personaId LIMIT 1")
    fun observeVirtualHomeCompanion(personaId: String): Flow<VirtualHomeCompanionEntity?>

    @Query("SELECT * FROM virtual_home_companions WHERE personaId = :personaId LIMIT 1")
    suspend fun getVirtualHomeCompanionOnce(personaId: String): VirtualHomeCompanionEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertVirtualHomeCompanion(companion: VirtualHomeCompanionEntity)

    @Query("DELETE FROM virtual_home_companions WHERE personaId = :personaId")
    suspend fun deleteVirtualHomeCompanion(personaId: String)

    // --- Cloud Sync Helpers ---
    @Query("SELECT * FROM ai_profiles")
    suspend fun getAllAiProfilesOnce(): List<AiProfileEntity>

    @Query("SELECT * FROM conversations")
    suspend fun getAllConversationsOnce(): List<ConversationEntity>

    @Query("SELECT * FROM messages")
    suspend fun getAllMessagesOnce(): List<MessageEntity>

    @Query(
        "SELECT COUNT(*) || ':' || COALESCE(MAX(id), 0) || ':' || " +
            "COALESCE(SUM(LENGTH(content)), 0) || ':' || " +
            "COALESCE(SUM(isEdited), 0) || ':' || " +
            "COALESCE(SUM(hasStatDelta), 0) FROM messages"
    )
    fun observeMessagesChangeToken(): Flow<String>

    @Query("SELECT * FROM calendar_events")
    suspend fun getAllCalendarEventsOnce(): List<CalendarEventEntity>

    @Query("SELECT * FROM ai_diary_pages")
    suspend fun getAllAiDiaryPagesOnce(): List<AiDiaryPageEntity>

    @Query("SELECT * FROM virtual_home_companions")
    suspend fun getAllVirtualHomeCompanionsOnce(): List<VirtualHomeCompanionEntity>

    @Upsert
    suspend fun insertAiProfiles(profiles: List<AiProfileEntity>)

    @Upsert
    suspend fun insertConversations(conversations: List<ConversationEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMessages(messages: List<MessageEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMessagesReturningIds(messages: List<MessageEntity>): List<Long>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMacros(macros: List<AiMacroEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCalendarEvents(events: List<CalendarEventEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertUserNotebookPages(pages: List<UserNotebookPageEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAiDiaryPages(pages: List<AiDiaryPageEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertVirtualHomeCompanions(companions: List<VirtualHomeCompanionEntity>)

    @Query("DELETE FROM messages")
    suspend fun deleteAllMessages()

    @Query("DELETE FROM conversations")
    suspend fun deleteAllConversations()

    @Query("DELETE FROM ai_macros")
    suspend fun deleteAllMacros()

    @Query("DELETE FROM calendar_events")
    suspend fun deleteAllCalendarEvents()

    @Query("DELETE FROM user_notebook_pages")
    suspend fun deleteAllUserNotebookPages()

    @Query("DELETE FROM ai_diary_pages")
    suspend fun deleteAllAiDiaryPages()

    @Query("DELETE FROM virtual_home_companions")
    suspend fun deleteAllVirtualHomeCompanions()

    @Query("DELETE FROM ai_profiles")
    suspend fun deleteAllAiProfiles()

    @androidx.room.Transaction
    suspend fun clearAllUserDataForAccountSwitch() {
        deleteAllMessages()
        deleteAllConversations()
        deleteAllMacros()
        deleteAllCalendarEvents()
        deleteAllUserNotebookPages()
        deleteAllAiDiaryPages()
        deleteAllVirtualHomeCompanions()
        deleteAllAiProfiles()
    }
}
