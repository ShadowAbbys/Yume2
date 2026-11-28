package com.example

import android.content.Context
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AiMacroEntity
import com.example.data.local.AiProfileEntity
import com.example.data.local.AvatarPreset
import com.example.data.local.ConversationEntity
import com.example.data.local.MacroCategory
import com.example.data.local.NexoDatabase
import com.example.data.local.ResponseStyle
import com.example.data.preferences.ApiConfigStore
import com.example.data.remote.AiChatService
import com.example.data.remote.LocalNanoAiService
import com.example.data.repository.ChatRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class MacroPersistenceTest {

    private lateinit var context: Context
    private lateinit var db: NexoDatabase
    private lateinit var configStore: ApiConfigStore
    private lateinit var repository: ChatRepository

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, NexoDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        configStore = ApiConfigStore(context)
        repository = ChatRepository(
            chatDao = db.chatDao(),
            configStore = configStore,
            aiChatService = AiChatService(LocalNanoAiService())
        )
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun `saving edited AI profile preserves existing macros`() = runBlocking {
        val initial = createProfile("test_persona_1", "Yume")
        db.chatDao().insertAiProfile(initial)

        val macroId = repository.saveMacro(
            existingId = null,
            personaId = initial.id,
            title = "Al abrir Discord",
            targetPackage = "com.discord",
            targetAppName = "Discord",
            triggerContext = "Saluda al usuario",
            cooldownMinutes = 10,
            isEnabled = true
        )

        repository.saveAiProfile(
            existingId = initial.id,
            name = "Yume Editada",
            tagline = "Mejor amiga",
            appearance = "Cabello largo",
            personality = "Muy cálida y divertida",
            behaviorInstructions = "Natural",
            responseStyle = ResponseStyle.BALANCED,
            avatarType = AvatarPreset.ORB,
            avatarPath = null,
            openingPrompt = "¡Hola!"
        )

        val macrosAfterSave = repository.observeMacrosForPersona(initial.id).first()
        assertEquals(1, macrosAfterSave.size)
        assertEquals(macroId, macrosAfterSave.first().id)
        assertEquals("Al abrir Discord", macrosAfterSave.first().title)
    }

    @Test
    fun `global macro supports all-chats and specific character assignments`() = runBlocking {
        val yume = createProfile("persona_yume", "Yume")
        val kael = createProfile("persona_kael", "Kael")
        db.chatDao().insertAiProfile(yume)
        db.chatDao().insertAiProfile(kael)

        val allChatsId = repository.saveMacro(
            existingId = null,
            personaId = null,
            title = "Check-in nocturno",
            targetPackage = "com.spotify.music",
            targetAppName = "Spotify",
            triggerContext = "Pregunta qué canción escucha",
            cooldownMinutes = 15,
            isEnabled = true,
            isGlobal = true,
            category = MacroCategory.WELLNESS,
            assignedPersonaIds = emptyList()
        )

        val allChatsMacro = db.chatDao().getMacroById(allChatsId)
        assertNotNull(allChatsMacro)
        assertTrue(allChatsMacro!!.isGlobal)
        assertNull(allChatsMacro.personaId)
        assertTrue(allChatsMacro.isAllChatsScope())
        assertTrue(allChatsMacro.appliesToPersona(yume.id))
        assertTrue(allChatsMacro.appliesToPersona(kael.id))

        // Unlinking Yume converts an "all chats" global macro to all other known profiles
        repository.toggleGlobalMacroPersonaLink(allChatsId, yume.id, linked = false)
        val narrowed = db.chatDao().getMacroById(allChatsId)!!
        assertFalse(narrowed.appliesToPersona(yume.id))
        assertTrue(narrowed.appliesToPersona(kael.id))

        // Re-linking Yume adds Yume back
        repository.toggleGlobalMacroPersonaLink(allChatsId, yume.id, linked = true)
        val relinked = db.chatDao().getMacroById(allChatsId)!!
        assertTrue(relinked.appliesToPersona(yume.id))
        assertTrue(relinked.appliesToPersona(kael.id))
    }

    @Test
    fun `cloning global macro creates independent per-character copies preserving category`() = runBlocking {
        val p1 = createProfile("p1", "Sora")
        val p2 = createProfile("p2", "Ren")
        db.chatDao().insertAiProfile(p1)
        db.chatDao().insertAiProfile(p2)

        val globalId = repository.saveMacro(
            existingId = null,
            personaId = null,
            title = "Modo estudio",
            targetPackage = "com.notion.id",
            targetAppName = "Notion",
            triggerContext = "Anima al usuario a estudiar",
            cooldownMinutes = 30,
            isEnabled = true,
            isGlobal = true,
            category = MacroCategory.PRODUCTIVITY
        )

        val clonedCount = repository.cloneMacroToPersonas(globalId, listOf(p1.id, p2.id))
        assertEquals(2, clonedCount)

        val p1Macros = repository.observeMacrosForPersona(p1.id).first()
        val p2Macros = repository.observeMacrosForPersona(p2.id).first()
        assertEquals(1, p1Macros.size)
        assertEquals(1, p2Macros.size)
        assertFalse(p1Macros.first().isGlobal)
        assertEquals(MacroCategory.PRODUCTIVITY, p1Macros.first().category)
        assertEquals("Modo estudio", p2Macros.first().title)
    }

    @Test
    fun `custom categories can be added renamed and deleted safely`() = runBlocking {
        repository.addMacroCategory("Estudio")
        assertTrue(configStore.configFlow.first().customMacroCategories.contains("Estudio"))

        val macroId = repository.saveMacro(
            existingId = null,
            personaId = null,
            title = "Focus",
            targetPackage = "com.android.chrome",
            targetAppName = "Chrome",
            triggerContext = "Recuerda evitar distracciones",
            cooldownMinutes = 20,
            isGlobal = true,
            category = "Estudio"
        )

        repository.renameMacroCategory("Estudio", "Concentración")
        assertFalse(configStore.configFlow.first().customMacroCategories.contains("Estudio"))
        assertTrue(configStore.configFlow.first().customMacroCategories.contains("Concentración"))
        assertEquals("Concentración", db.chatDao().getMacroById(macroId)?.category)

        repository.deleteMacroCategory("Concentración")
        assertFalse(configStore.configFlow.first().customMacroCategories.contains("Concentración"))
        assertEquals(MacroCategory.GENERAL, db.chatDao().getMacroById(macroId)?.category)
    }

    @Test
    fun `deleting profile removes character macros but keeps global macros and cleans assignments`() = runBlocking {
        val p1 = createProfile("del_p1", "Aoi")
        val p2 = createProfile("del_p2", "Mika")
        db.chatDao().insertAiProfile(p1)
        db.chatDao().insertAiProfile(p2)

        val charMacroId = repository.saveMacro(
            existingId = null,
            personaId = p1.id,
            title = "Solo Aoi",
            targetPackage = "com.whatsapp",
            targetAppName = "WhatsApp",
            triggerContext = "Saluda",
            cooldownMinutes = 10,
            isGlobal = false
        )
        val globalSharedId = repository.saveMacro(
            existingId = null,
            personaId = null,
            title = "Global compartida",
            targetPackage = "com.instagram.android",
            targetAppName = "Instagram",
            triggerContext = "Comenta",
            cooldownMinutes = 10,
            isGlobal = true,
            assignedPersonaIds = listOf(p1.id, p2.id)
        )
        val globalOnlyDeletedId = repository.saveMacro(
            existingId = null,
            personaId = null,
            title = "Global solo Aoi",
            targetPackage = "com.zhiliaoapp.musically",
            targetAppName = "TikTok",
            triggerContext = "Reacciona",
            cooldownMinutes = 10,
            isGlobal = true,
            assignedPersonaIds = listOf(p1.id)
        )

        repository.deleteAiProfile(p1.id)

        assertNull(db.chatDao().getMacroById(charMacroId))
        val sharedAfter = db.chatDao().getMacroById(globalSharedId)!!
        assertTrue(sharedAfter.isGlobal)
        assertTrue(sharedAfter.isEnabled)
        assertEquals(listOf(p2.id), sharedAfter.parsedAssignedPersonaIds())

        // Global macro that only targeted deleted profile stays preserved, disabled with empty list
        val singleAfter = db.chatDao().getMacroById(globalOnlyDeletedId)!!
        assertTrue(singleAfter.isGlobal)
        assertFalse(singleAfter.isEnabled)
        assertTrue(singleAfter.parsedAssignedPersonaIds().isEmpty())
    }

    @Test
    fun `resolveMacroPersona prefers latest active conversation within assigned global scope`() = runBlocking {
        val p1 = createProfile("res_p1", "Hana")
        val p2 = createProfile("res_p2", "Kuro")
        db.chatDao().insertAiProfile(p1)
        db.chatDao().insertAiProfile(p2)

        db.chatDao().insertConversation(
            ConversationEntity(
                title = "Kuro",
                personaId = p2.id,
                personaName = "Kuro",
                personaTagline = "Rival",
                lastMessagePreview = "Hola",
                updatedAt = 2000L,
                createdAt = 1000L
            )
        )

        val globalMacro = AiMacroEntity(
            id = 99L,
            personaId = null,
            title = "Global",
            targetPackage = "com.discord",
            targetAppName = "Discord",
            triggerContext = "Context",
            cooldownMinutes = 10,
            isGlobal = true,
            category = MacroCategory.SOCIAL,
            assignedPersonaIds = "${p1.id},${p2.id}"
        )

        val resolved = repository.resolveMacroPersona(globalMacro)
        assertEquals(p2.id, resolved.id)

        val overrideResolved = repository.resolveMacroPersona(globalMacro, overridePersonaId = p1.id)
        assertEquals(p1.id, overrideResolved.id)
    }

    @Test
    fun `migration 15 to 16 preserves legacy macros and makes personaId nullable`() {
        val dbName = "migration_15_16_test.db"
        context.deleteDatabase(dbName)
        val helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbName)
                .callback(object : SupportSQLiteOpenHelper.Callback(15) {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        db.execSQL(
                            """
                            CREATE TABLE IF NOT EXISTS `ai_profiles` (
                                `id` TEXT NOT NULL PRIMARY KEY
                            )
                            """.trimIndent()
                        )
                        db.execSQL("INSERT INTO `ai_profiles` (`id`) VALUES ('p_legacy')")
                        db.execSQL(
                            """
                            CREATE TABLE IF NOT EXISTS `ai_macros` (
                                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                                `personaId` TEXT NOT NULL,
                                `title` TEXT NOT NULL,
                                `triggerType` TEXT NOT NULL,
                                `targetPackage` TEXT NOT NULL,
                                `targetAppName` TEXT NOT NULL,
                                `triggerContext` TEXT NOT NULL,
                                `cooldownMinutes` INTEGER NOT NULL,
                                `isEnabled` INTEGER NOT NULL,
                                `lastTriggeredAt` INTEGER NOT NULL,
                                `createdAt` INTEGER NOT NULL,
                                FOREIGN KEY(`personaId`) REFERENCES `ai_profiles`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                            )
                            """.trimIndent()
                        )
                        db.execSQL(
                            """
                            INSERT INTO `ai_macros` (
                                `id`, `personaId`, `title`, `triggerType`, `targetPackage`,
                                `targetAppName`, `triggerContext`, `cooldownMinutes`,
                                `isEnabled`, `lastTriggeredAt`, `createdAt`
                            ) VALUES (
                                1, 'p_legacy', 'Legacy Discord', 'APP_OPENED', 'com.discord',
                                'Discord', 'Saluda', 15, 1, 0, 12345
                            )
                            """.trimIndent()
                        )
                    }

                    override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                })
                .build()
        )

        val writable = helper.writableDatabase
        NexoDatabase.MIGRATION_15_16.migrate(writable)

        // Verify legacy row migrated cleanly
        writable.query("SELECT id, personaId, title, isGlobal, category, assignedPersonaIds FROM ai_macros WHERE id = 1").use { cursor ->
            assertTrue(cursor.moveToFirst())
            assertEquals("p_legacy", cursor.getString(1))
            assertEquals("Legacy Discord", cursor.getString(2))
            assertEquals(0, cursor.getInt(3))
            assertEquals("General", cursor.getString(4))
            assertEquals("", cursor.getString(5))
        }

        // Verify inserting a global macro with NULL personaId succeeds after migration
        writable.execSQL(
            """
            INSERT INTO `ai_macros` (
                `personaId`, `title`, `triggerType`, `targetPackage`, `targetAppName`,
                `triggerContext`, `cooldownMinutes`, `isEnabled`, `lastTriggeredAt`,
                `createdAt`, `isGlobal`, `category`, `assignedPersonaIds`
            ) VALUES (
                NULL, 'Global Test', 'APP_OPENED', 'com.spotify.music', 'Spotify',
                'Saluda', 10, 1, 0, 99999, 1, 'Roleplay', ''
            )
            """.trimIndent()
        )
        writable.query("SELECT personaId, isGlobal, category FROM ai_macros WHERE title = 'Global Test'").use { cursor ->
            assertTrue(cursor.moveToFirst())
            assertTrue(cursor.isNull(0))
            assertEquals(1, cursor.getInt(1))
            assertEquals("Roleplay", cursor.getString(2))
        }

        writable.close()
        context.deleteDatabase(dbName)
    }

    @Test
    fun `macro saves and updates allowReply and maxReplyTurns accurately`() = runBlocking {
        val profile = createProfile("test_p_reply", "Kanon")
        db.chatDao().insertAiProfile(profile)

        val macroId = repository.saveMacro(
            existingId = null,
            personaId = profile.id,
            title = "Responder Discord",
            targetPackage = "com.discord",
            targetAppName = "Discord",
            triggerContext = "¿Qué haces en Discord?",
            cooldownMinutes = 5,
            isEnabled = true,
            isGlobal = false,
            allowReply = true,
            maxReplyTurns = 3
        )

        val loaded = db.chatDao().getMacroById(macroId)
        assertNotNull(loaded)
        assertTrue(loaded!!.allowReply)
        assertEquals(3, loaded.maxReplyTurns)

        repository.saveMacro(
            existingId = macroId,
            personaId = profile.id,
            title = "Responder Discord",
            targetPackage = "com.discord",
            targetAppName = "Discord",
            triggerContext = "¿Qué haces en Discord?",
            cooldownMinutes = 5,
            isEnabled = true,
            isGlobal = false,
            allowReply = false,
            maxReplyTurns = 1
        )

        val updated = db.chatDao().getMacroById(macroId)
        assertNotNull(updated)
        assertFalse(updated!!.allowReply)
        assertEquals(1, updated.maxReplyTurns)
    }

    @Test
    fun `migration 16 to 17 adds allowReply and maxReplyTurns columns`() {
        val dbName = "migration_16_17_test.db"
        context.deleteDatabase(dbName)
        val helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbName)
                .callback(object : SupportSQLiteOpenHelper.Callback(16) {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        db.execSQL(
                            """
                            CREATE TABLE IF NOT EXISTS `ai_macros` (
                                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                                `personaId` TEXT,
                                `title` TEXT NOT NULL,
                                `triggerType` TEXT NOT NULL,
                                `targetPackage` TEXT NOT NULL,
                                `targetAppName` TEXT NOT NULL,
                                `triggerContext` TEXT NOT NULL,
                                `cooldownMinutes` INTEGER NOT NULL,
                                `isEnabled` INTEGER NOT NULL,
                                `lastTriggeredAt` INTEGER NOT NULL,
                                `createdAt` INTEGER NOT NULL,
                                `isGlobal` INTEGER NOT NULL DEFAULT 0,
                                `category` TEXT NOT NULL DEFAULT 'General',
                                `assignedPersonaIds` TEXT NOT NULL DEFAULT ''
                            )
                            """.trimIndent()
                        )
                        db.execSQL(
                            """
                            INSERT INTO `ai_macros` (
                                `id`, `personaId`, `title`, `triggerType`, `targetPackage`,
                                `targetAppName`, `triggerContext`, `cooldownMinutes`,
                                `isEnabled`, `lastTriggeredAt`, `createdAt`, `isGlobal`,
                                `category`, `assignedPersonaIds`
                            ) VALUES (
                                1, 'p1', 'Legacy Rule', 'APP_OPENED', 'com.discord',
                                'Discord', 'Pregunta', 5, 1, 0, 12345, 0, 'General', ''
                            )
                            """.trimIndent()
                        )
                    }

                    override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                })
                .build()
        )

        val writable = helper.writableDatabase
        NexoDatabase.MIGRATION_16_17.migrate(writable)

        writable.query("SELECT id, title, allowReply, maxReplyTurns FROM ai_macros WHERE id = 1").use { cursor ->
            assertTrue(cursor.moveToFirst())
            assertEquals("Legacy Rule", cursor.getString(1))
            assertEquals(1, cursor.getInt(2))
            assertEquals(1, cursor.getInt(3))
        }

        writable.close()
        context.deleteDatabase(dbName)
    }

    @Test
    fun `migration 17 to 18 adds voice message audio columns to messages`() {
        val dbName = "migration_17_18_test.db"
        context.deleteDatabase(dbName)
        val helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbName)
                .callback(object : SupportSQLiteOpenHelper.Callback(17) {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        db.execSQL(
                            """
                            CREATE TABLE IF NOT EXISTS `messages` (
                                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                                `conversationId` INTEGER NOT NULL,
                                `role` TEXT NOT NULL,
                                `content` TEXT NOT NULL,
                                `timestamp` INTEGER NOT NULL,
                                `modelUsed` TEXT NOT NULL DEFAULT '',
                                `isEdited` INTEGER NOT NULL DEFAULT 0,
                                `senderPersonaId` TEXT,
                                `statAffectionDelta` INTEGER NOT NULL DEFAULT 0,
                                `statDisgustDelta` INTEGER NOT NULL DEFAULT 0,
                                `statProgressDelta` INTEGER NOT NULL DEFAULT 0,
                                `hasStatDelta` INTEGER NOT NULL DEFAULT 0,
                                `imagePath` TEXT,
                                `choicesJson` TEXT NOT NULL DEFAULT '[]',
                                `sceneMood` TEXT NOT NULL DEFAULT '',
                                `sceneLocation` TEXT NOT NULL DEFAULT ''
                            )
                            """.trimIndent()
                        )
                        db.execSQL(
                            """
                            INSERT INTO `messages` (
                                `id`, `conversationId`, `role`, `content`, `timestamp`
                            ) VALUES (1, 10, 'user', 'Hola', 1700000000)
                            """.trimIndent()
                        )
                    }

                    override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                })
                .build()
        )

        val writable = helper.writableDatabase
        NexoDatabase.MIGRATION_17_18.migrate(writable)

        writable.query("SELECT id, content, audioPath, audioDurationMs, audioWaveform FROM messages WHERE id = 1").use { cursor ->
            assertTrue(cursor.moveToFirst())
            assertEquals("Hola", cursor.getString(1))
            assertTrue(cursor.isNull(2))
            assertEquals(0L, cursor.getLong(3))
            assertEquals("", cursor.getString(4))
        }

        writable.close()
        context.deleteDatabase(dbName)
    }

    @Test
    fun `migration 18 to 19 adds isNsfwAllowed to ai_profiles`() {
        val dbName = "migration_18_19_test.db"
        context.deleteDatabase(dbName)
        val helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbName)
                .callback(object : SupportSQLiteOpenHelper.Callback(18) {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        db.execSQL(
                            """
                            CREATE TABLE IF NOT EXISTS `ai_profiles` (
                                `id` TEXT PRIMARY KEY NOT NULL,
                                `name` TEXT NOT NULL,
                                `tagline` TEXT NOT NULL,
                                `personality` TEXT NOT NULL,
                                `behaviorInstructions` TEXT NOT NULL,
                                `responseStyle` TEXT NOT NULL,
                                `avatarType` TEXT NOT NULL,
                                `isBuiltIn` INTEGER NOT NULL,
                                `updatedAt` INTEGER NOT NULL
                            )
                            """.trimIndent()
                        )
                        db.execSQL(
                            """
                            INSERT INTO `ai_profiles` (
                                `id`, `name`, `tagline`, `personality`, `behaviorInstructions`,
                                `responseStyle`, `avatarType`, `isBuiltIn`, `updatedAt`
                            ) VALUES ('yume', 'Yume', 'Tag', 'Pers', 'Beh', 'balanced', 'orb', 1, 1000)
                            """.trimIndent()
                        )
                    }

                    override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                })
                .build()
        )

        val writable = helper.writableDatabase
        NexoDatabase.MIGRATION_18_19.migrate(writable)

        writable.query("SELECT id, name, isNsfwAllowed FROM ai_profiles WHERE id = 'yume'").use { cursor ->
            assertTrue(cursor.moveToFirst())
            assertEquals("yume", cursor.getString(0))
            assertEquals("Yume", cursor.getString(1))
            assertEquals(0, cursor.getInt(2))
        }

        writable.close()
        context.deleteDatabase(dbName)
    }

    private fun createProfile(id: String, name: String): AiProfileEntity =
        AiProfileEntity(
            id = id,
            name = name,
            tagline = "Compañera",
            personality = "Cálida",
            behaviorInstructions = "Natural",
            responseStyle = ResponseStyle.BALANCED,
            avatarType = AvatarPreset.ORB
        )
}
