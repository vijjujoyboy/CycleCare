package com.example.infrastructure.database

import android.content.Context
import android.os.Build
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.infrastructure.security.DatabaseKeyManager
import net.zetetic.database.sqlcipher.SupportOpenHelperFactory

@Database(
    entities = [
        AppProfileEntity::class,
        PeriodEntryEntity::class,
        PeriodDayLogEntity::class,
        SymptomLogEntity::class,
        PainLogEntity::class,
        RemedySessionEntity::class,
        ReminderSettingEntity::class,
        DailyHabitLogEntity::class,
        MedicationReminderEntity::class,
        SymptomPatternAlertEntity::class,
        DailySymptomCheckInEntity::class,
        PhaseJournalEntryEntity::class,
        FertilityObservationEntity::class,
        HealthRecordEntity::class,
        PregnancyCheckInEntity::class,
        PerimenopauseLogEntity::class,
    ],
    version = 12,
    exportSchema = false,
)
abstract class CycleCareDatabase : RoomDatabase() {
    abstract fun appProfileDao(): AppProfileDao
    abstract fun periodDao(): PeriodDao
    abstract fun symptomDao(): SymptomDao
    abstract fun painAndRemedyDao(): PainAndRemedyDao
    abstract fun reminderDao(): ReminderDao
    abstract fun dailyHabitDao(): DailyHabitDao
    abstract fun medicationReminderDao(): MedicationReminderDao
    abstract fun symptomPatternAlertDao(): SymptomPatternAlertDao
    abstract fun dailyCheckInDao(): DailyCheckInDao
    abstract fun phaseJournalDao(): PhaseJournalDao
    abstract fun fertilityObservationDao(): FertilityObservationDao
    abstract fun healthRecordDao(): HealthRecordDao
    abstract fun pregnancyCheckInDao(): PregnancyCheckInDao
    abstract fun perimenopauseLogDao(): PerimenopauseLogDao

    companion object {
        private const val DATABASE_NAME = "cyclecare_local.db"

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `daily_habit_logs` (
                        `date` TEXT NOT NULL,
                        `waterMl` INTEGER NOT NULL,
                        `waterGoalMl` INTEGER NOT NULL,
                        `walkingSteps` INTEGER NOT NULL,
                        `runningMinutes` INTEGER NOT NULL,
                        `stretchingMinutes` INTEGER NOT NULL,
                        `herbalTeaCount` INTEGER NOT NULL,
                        `balancedMealsCount` INTEGER NOT NULL,
                        `junkFoodCount` INTEGER NOT NULL,
                        `highSugarCount` INTEGER NOT NULL,
                        `caffeineCount` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`date`)
                    )
                    """.trimIndent(),
                )
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `medication_reminders` (
                        `id` TEXT NOT NULL,
                        `name` TEXT NOT NULL,
                        `dosageOrNote` TEXT NOT NULL,
                        `localTime` TEXT NOT NULL,
                        `enabled` INTEGER NOT NULL,
                        `discreetNotification` INTEGER NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent(),
                )
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE `app_profiles` ADD COLUMN `patternAlertsEnabled` INTEGER NOT NULL DEFAULT 1",
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `symptom_pattern_alerts` (
                        `ruleId` TEXT NOT NULL,
                        `lastFingerprint` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `summary` TEXT NOT NULL,
                        `consultationAdvice` TEXT NOT NULL,
                        `urgency` TEXT NOT NULL,
                        `latestDateIso` TEXT NOT NULL,
                        `evidenceDatesCsv` TEXT NOT NULL,
                        `detectedAt` INTEGER NOT NULL,
                        `lastNotifiedFingerprint` TEXT,
                        `lastNotifiedAt` INTEGER,
                        `acknowledgedFingerprint` TEXT,
                        `acknowledgedAt` INTEGER,
                        PRIMARY KEY(`ruleId`)
                    )
                    """.trimIndent(),
                )
            }
        }

        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE `app_profiles` ADD COLUMN `themePalette` TEXT NOT NULL DEFAULT 'PLUM_IVORY'",
                )
                db.execSQL(
                    "ALTER TABLE `app_profiles` ADD COLUMN `profileIconId` TEXT NOT NULL DEFAULT 'BLOOM'",
                )
                db.execSQL(
                    "ALTER TABLE `app_profiles` ADD COLUMN `profilePhotoUri` TEXT",
                )
            }
        }

        val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `daily_symptom_check_ins` (
                        `date` TEXT NOT NULL,
                        `mood` TEXT,
                        `flowIntensity` TEXT NOT NULL,
                        `discomfortLevel` INTEGER NOT NULL,
                        `discomfortTagsCsv` TEXT NOT NULL,
                        `notes` TEXT,
                        `updatedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`date`)
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_daily_symptom_check_ins_updatedAt` ON `daily_symptom_check_ins` (`updatedAt`)",
                )
            }
        }

        val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE `app_profiles` ADD COLUMN `aiInsightsEnabled` INTEGER NOT NULL DEFAULT 0",
                )
            }
        }

        val MIGRATION_7_8 = object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `phase_journal_entries` (
                        `id` TEXT NOT NULL,
                        `date` TEXT NOT NULL,
                        `cycleDay` INTEGER,
                        `phase` TEXT NOT NULL,
                        `contextTag` TEXT,
                        `title` TEXT,
                        `reflectionText` TEXT NOT NULL,
                        `moodContext` TEXT,
                        `createdAt` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_phase_journal_entries_date` ON `phase_journal_entries` (`date`)",
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_phase_journal_entries_phase` ON `phase_journal_entries` (`phase`)",
                )
            }
        }

        val MIGRATION_8_9 = object : Migration(8, 9) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE `app_profiles` ADD COLUMN `trackingMode` TEXT NOT NULL DEFAULT 'STANDARD'",
                )
                db.execSQL(
                    "ALTER TABLE `app_profiles` ADD COLUMN `pregnancyLmpDate` TEXT",
                )
                db.execSQL(
                    "ALTER TABLE `app_profiles` ADD COLUMN `pregnancyDueDate` TEXT",
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `fertility_observations` (
                        `id` TEXT NOT NULL,
                        `date` TEXT NOT NULL,
                        `bbtCelsius` REAL,
                        `cervicalMucus` TEXT NOT NULL,
                        `lhTestResult` TEXT NOT NULL,
                        `notes` TEXT,
                        `updatedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS `index_fertility_observations_date` ON `fertility_observations` (`date`)",
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `health_records` (
                        `id` TEXT NOT NULL,
                        `date` TEXT NOT NULL,
                        `category` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `providerName` TEXT,
                        `summary` TEXT NOT NULL,
                        `attachmentUri` TEXT,
                        `createdAt` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_health_records_date` ON `health_records` (`date`)",
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `pregnancy_check_ins` (
                        `id` TEXT NOT NULL,
                        `date` TEXT NOT NULL,
                        `gestationalWeek` INTEGER,
                        `fetalMovementCount` INTEGER,
                        `bloodPressureNote` TEXT,
                        `notes` TEXT NOT NULL,
                        `warningSignFlagged` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_pregnancy_check_ins_date` ON `pregnancy_check_ins` (`date`)",
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `perimenopause_logs` (
                        `id` TEXT NOT NULL,
                        `date` TEXT NOT NULL,
                        `hotFlashCount` INTEGER NOT NULL,
                        `nightSweatsSeverity` INTEGER NOT NULL,
                        `sleepDisruptionSeverity` INTEGER NOT NULL,
                        `cycleShiftNote` TEXT,
                        `notes` TEXT,
                        `updatedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS `index_perimenopause_logs_date` ON `perimenopause_logs` (`date`)",
                )
            }
        }

        val MIGRATION_9_10 = object : Migration(9, 10) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE `daily_symptom_check_ins` ADD COLUMN `energyLevel` TEXT",
                )
            }
        }

        val MIGRATION_10_11 = object : Migration(10, 11) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE `app_profiles` ADD COLUMN `displayName` TEXT NOT NULL DEFAULT ''",
                )
                db.execSQL(
                    "ALTER TABLE `app_profiles` ADD COLUMN `termsAccepted` INTEGER NOT NULL DEFAULT 0",
                )
                db.execSQL(
                    "ALTER TABLE `app_profiles` ADD COLUMN `termsAcceptedAt` INTEGER",
                )
            }
        }

        val MIGRATION_11_12 = object : Migration(11, 12) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE `app_profiles` ADD COLUMN `smokingStatus` TEXT NOT NULL DEFAULT 'UNSPECIFIED'",
                )
                db.execSQL(
                    "ALTER TABLE `daily_habit_logs` ADD COLUMN `smokingCount` INTEGER NOT NULL DEFAULT 0",
                )
            }
        }

        val ALL_MIGRATIONS = arrayOf(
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
        )

        @Volatile
        private var INSTANCE: CycleCareDatabase? = null

        fun getInstance(context: Context): CycleCareDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: buildEncryptedDatabase(context.applicationContext).also { INSTANCE = it }
            }
        }

        private fun buildEncryptedDatabase(appContext: Context): CycleCareDatabase {
            val builder = Room.databaseBuilder(
                appContext,
                CycleCareDatabase::class.java,
                DATABASE_NAME,
            ).addMigrations(*ALL_MIGRATIONS)

            if (!Build.FINGERPRINT.equals("robolectric", ignoreCase = true)) {
                DatabaseKeyManager.ensureSqlCipherLoaded()
                val keyManager = DatabaseKeyManager.from(appContext)
                val hexPassphrase = keyManager.getOrCreateHexPassphrase()
                DatabaseKeyManager.migratePlaintextDatabaseIfNeeded(
                    context = appContext,
                    databaseName = DATABASE_NAME,
                    hexPassphrase = hexPassphrase,
                )
                val factory = SupportOpenHelperFactory(hexPassphrase.toByteArray(Charsets.UTF_8))
                builder.openHelperFactory(factory)
            }

            return builder.build()
        }

        fun resetEncryptionKeyAndFiles(context: Context) {
            synchronized(this) {
                val appContext = context.applicationContext
                runCatching { INSTANCE?.close() }
                INSTANCE = null
                DatabaseKeyManager.deleteDatabaseAndCompanions(appContext, DATABASE_NAME)
                DatabaseKeyManager.from(appContext).clearKeys()
            }
        }

        fun buildInMemory(context: Context): CycleCareDatabase {
            return Room.inMemoryDatabaseBuilder(
                context.applicationContext,
                CycleCareDatabase::class.java,
            ).allowMainThreadQueries().build()
        }
    }
}
