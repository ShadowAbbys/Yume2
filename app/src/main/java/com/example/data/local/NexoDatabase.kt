package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        AiProfileEntity::class,
        ConversationEntity::class,
        MessageEntity::class,
        AiMacroEntity::class,
        CalendarEventEntity::class,
        UserNotebookPageEntity::class,
        AiDiaryPageEntity::class,
        VirtualHomeCompanionEntity::class
    ],
    version = 19,
    exportSchema = false
)
abstract class NexoDatabase : RoomDatabase() {
    abstract fun chatDao(): ChatDao

    companion object {
        @Volatile
        private var INSTANCE: NexoDatabase? = null

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `ai_profiles` (
                        `id` TEXT NOT NULL,
                        `name` TEXT NOT NULL,
                        `tagline` TEXT NOT NULL,
                        `personality` TEXT NOT NULL,
                        `behaviorInstructions` TEXT NOT NULL,
                        `responseStyle` TEXT NOT NULL,
                        `avatarType` TEXT NOT NULL,
                        `avatarPath` TEXT,
                        `isBuiltIn` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
            }
        }

        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE `ai_profiles` ADD COLUMN `openingPrompt` TEXT NOT NULL DEFAULT ''"
                )
                db.execSQL(
                    "ALTER TABLE `messages` ADD COLUMN `isEdited` INTEGER NOT NULL DEFAULT 0"
                )
            }
        }

        private val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE `conversations` ADD COLUMN `isGroup` INTEGER NOT NULL DEFAULT 0"
                )
                db.execSQL(
                    "ALTER TABLE `conversations` ADD COLUMN `participantIds` TEXT NOT NULL DEFAULT ''"
                )
                db.execSQL(
                    "ALTER TABLE `messages` ADD COLUMN `senderPersonaId` TEXT"
                )
            }
        }

        private val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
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
                    "CREATE INDEX IF NOT EXISTS `index_ai_macros_personaId` ON `ai_macros` (`personaId`)"
                )
            }
        }

        private val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE `ai_profiles` ADD COLUMN `voiceMode` TEXT NOT NULL DEFAULT 'bank'"
                )
                db.execSQL(
                    "ALTER TABLE `ai_profiles` ADD COLUMN `voicePresetId` TEXT NOT NULL DEFAULT 'sweet_soft'"
                )
                db.execSQL(
                    "ALTER TABLE `ai_profiles` ADD COLUMN `voicePrompt` TEXT NOT NULL DEFAULT ''"
                )
            }
        }

        private val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE `ai_profiles` ADD COLUMN `relationshipStage` TEXT NOT NULL DEFAULT 'conocidos'"
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `calendar_events` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `personaId` TEXT NOT NULL,
                        `dateKey` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `description` TEXT NOT NULL,
                        `authorType` TEXT NOT NULL,
                        `moodTag` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        FOREIGN KEY(`personaId`) REFERENCES `ai_profiles`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_calendar_events_personaId` ON `calendar_events` (`personaId`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_calendar_events_dateKey` ON `calendar_events` (`dateKey`)"
                )
            }
        }

        private val MIGRATION_7_8 = object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE `ai_profiles` ADD COLUMN `affection` INTEGER NOT NULL DEFAULT 20"
                )
                db.execSQL(
                    "ALTER TABLE `ai_profiles` ADD COLUMN `disgust` INTEGER NOT NULL DEFAULT 0"
                )
                db.execSQL(
                    "ALTER TABLE `ai_profiles` ADD COLUMN `relationshipProgress` INTEGER NOT NULL DEFAULT 10"
                )
            }
        }

        private val MIGRATION_8_9 = object : Migration(8, 9) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE `messages` ADD COLUMN `statAffectionDelta` INTEGER NOT NULL DEFAULT 0"
                )
                db.execSQL(
                    "ALTER TABLE `messages` ADD COLUMN `statDisgustDelta` INTEGER NOT NULL DEFAULT 0"
                )
                db.execSQL(
                    "ALTER TABLE `messages` ADD COLUMN `statProgressDelta` INTEGER NOT NULL DEFAULT 0"
                )
                db.execSQL(
                    "ALTER TABLE `messages` ADD COLUMN `hasStatDelta` INTEGER NOT NULL DEFAULT 0"
                )
            }
        }

        private val MIGRATION_9_10 = object : Migration(9, 10) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE `conversations` ADD COLUMN `isOfflineOnly` INTEGER NOT NULL DEFAULT 0"
                )
            }
        }

        private val MIGRATION_10_11 = object : Migration(10, 11) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE `ai_profiles` ADD COLUMN `nickname` TEXT NOT NULL DEFAULT ''"
                )
                db.execSQL(
                    "ALTER TABLE `ai_profiles` ADD COLUMN `appearance` TEXT NOT NULL DEFAULT ''"
                )
                db.execSQL(
                    "ALTER TABLE `messages` ADD COLUMN `imagePath` TEXT"
                )
            }
        }

        private val MIGRATION_11_12 = object : Migration(11, 12) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `user_notebook_pages` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `pageOrder` INTEGER NOT NULL,
                        `title` TEXT NOT NULL,
                        `noteText` TEXT NOT NULL,
                        `coverColorId` TEXT NOT NULL,
                        `paperStyle` TEXT NOT NULL,
                        `strokesJson` TEXT NOT NULL,
                        `stickersJson` TEXT NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        `createdAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `ai_diary_pages` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `personaId` TEXT NOT NULL,
                        `dateKey` TEXT NOT NULL,
                        `pageNumber` INTEGER NOT NULL,
                        `isOriginPage` INTEGER NOT NULL,
                        `title` TEXT NOT NULL,
                        `content` TEXT NOT NULL,
                        `moodTag` TEXT NOT NULL,
                        `revisionCount` INTEGER NOT NULL,
                        `lastSyncedMsgTimestamp` INTEGER NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        FOREIGN KEY(`personaId`) REFERENCES `ai_profiles`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_ai_diary_pages_personaId` ON `ai_diary_pages` (`personaId`)"
                )
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS `index_ai_diary_pages_personaId_dateKey` ON `ai_diary_pages` (`personaId`, `dateKey`)"
                )
            }
        }

        private val MIGRATION_12_13 = object : Migration(12, 13) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE `conversations` ADD COLUMN `isVisualNovel` INTEGER NOT NULL DEFAULT 0"
                )
                db.execSQL(
                    "ALTER TABLE `messages` ADD COLUMN `choicesJson` TEXT NOT NULL DEFAULT '[]'"
                )
                db.execSQL(
                    "ALTER TABLE `messages` ADD COLUMN `sceneMood` TEXT NOT NULL DEFAULT ''"
                )
                db.execSQL(
                    "ALTER TABLE `messages` ADD COLUMN `sceneLocation` TEXT NOT NULL DEFAULT ''"
                )
            }
        }

        private val MIGRATION_13_14 = object : Migration(13, 14) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `virtual_home_companions` (
                        `personaId` TEXT NOT NULL,
                        `aiFullBodyPhotoPath` TEXT,
                        `aiSpritePath` TEXT,
                        `aiSpriteDnaJson` TEXT NOT NULL,
                        `spriteStyleId` TEXT NOT NULL,
                        `userPosX` REAL NOT NULL,
                        `userPosY` REAL NOT NULL,
                        `aiPosX` REAL NOT NULL,
                        `aiPosY` REAL NOT NULL,
                        `hasBaby` INTEGER NOT NULL,
                        `babyName` TEXT NOT NULL,
                        `babySpritePath` TEXT,
                        `babyDnaJson` TEXT NOT NULL,
                        `babyTraitsSummary` TEXT NOT NULL,
                        `babyArrivedAt` INTEGER NOT NULL,
                        `totalInteractions` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`personaId`),
                        FOREIGN KEY(`personaId`) REFERENCES `ai_profiles`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_virtual_home_companions_personaId` ON `virtual_home_companions` (`personaId`)"
                )
            }
        }

        private val MIGRATION_14_15 = object : Migration(14, 15) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE `ai_profiles` ADD COLUMN `botUserPerception` TEXT NOT NULL DEFAULT ''"
                )
            }
        }

        val MIGRATION_15_16 = object : Migration(15, 16) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `ai_macros_new` (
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
                        `assignedPersonaIds` TEXT NOT NULL DEFAULT '',
                        FOREIGN KEY(`personaId`) REFERENCES `ai_profiles`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    INSERT INTO `ai_macros_new` (
                        `id`, `personaId`, `title`, `triggerType`, `targetPackage`, `targetAppName`,
                        `triggerContext`, `cooldownMinutes`, `isEnabled`, `lastTriggeredAt`, `createdAt`,
                        `isGlobal`, `category`, `assignedPersonaIds`
                    )
                    SELECT
                        `id`, `personaId`, `title`, `triggerType`, `targetPackage`, `targetAppName`,
                        `triggerContext`, `cooldownMinutes`, `isEnabled`, `lastTriggeredAt`, `createdAt`,
                        0, 'General', ''
                    FROM `ai_macros`
                    """.trimIndent()
                )
                db.execSQL("DROP TABLE `ai_macros`")
                db.execSQL("ALTER TABLE `ai_macros_new` RENAME TO `ai_macros`")
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_ai_macros_personaId` ON `ai_macros` (`personaId`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_ai_macros_category` ON `ai_macros` (`category`)"
                )
            }
        }

        val MIGRATION_16_17 = object : Migration(16, 17) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `ai_macros` ADD COLUMN `allowReply` INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE `ai_macros` ADD COLUMN `maxReplyTurns` INTEGER NOT NULL DEFAULT 1")
            }
        }

        val MIGRATION_17_18 = object : Migration(17, 18) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `messages` ADD COLUMN `audioPath` TEXT")
                db.execSQL("ALTER TABLE `messages` ADD COLUMN `audioDurationMs` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `messages` ADD COLUMN `audioWaveform` TEXT NOT NULL DEFAULT ''")
            }
        }

        val MIGRATION_18_19 = object : Migration(18, 19) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `ai_profiles` ADD COLUMN `isNsfwAllowed` INTEGER NOT NULL DEFAULT 0")
            }
        }

        fun getInstance(context: Context): NexoDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    NexoDatabase::class.java,
                    "nexo_chat.db"
                )
                    .addMigrations(
                        MIGRATION_1_2,
                        MIGRATION_2_3,
                        MIGRATION_3_4,
                        MIGRATION_4_5,
                        MIGRATION_5_6,
                        MIGRATION_6_7,
                        MIGRATION_7_8,
                        MIGRATION_8_9,
                        MIGRATION_9_10,
                        MIGRATION_10_11,
                        MIGRATION_11_12,
                        MIGRATION_12_13,
                        MIGRATION_13_14,
                        MIGRATION_14_15,
                        MIGRATION_15_16,
                        MIGRATION_16_17,
                        MIGRATION_17_18,
                        MIGRATION_18_19
                    )
                    .fallbackToDestructiveMigrationOnDowngrade()
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
