package com.yourname.medreminder.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

// Never use destructive migration: losing medicines would mean missed doses.
@Database(
    entities = [Medicine::class, DoseTime::class, DoseLog::class, StockEntry::class, Person::class],
    version = 6,
    exportSchema = true,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun medicineDao(): MedicineDao
    abstract fun doseLogDao(): DoseLogDao
    abstract fun stockDao(): StockDao
    abstract fun personDao(): PersonDao
    abstract fun backupDao(): BackupDao

    companion object {
        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `dose_logs` (" +
                        "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`medicineId` INTEGER NOT NULL, `date` INTEGER NOT NULL, " +
                        "`minuteOfDay` INTEGER NOT NULL, `scheduledAt` INTEGER NOT NULL, " +
                        "`medicineName` TEXT NOT NULL, `dose` TEXT NOT NULL, `givenAt` INTEGER)",
                )
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS `index_dose_logs_medicineId_date_minuteOfDay` " +
                        "ON `dose_logs` (`medicineId`, `date`, `minuteOfDay`)",
                )
            }
        }

        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `medicines` ADD COLUMN `doseAmount` REAL")
                db.execSQL("ALTER TABLE `medicines` ADD COLUMN `doseForm` TEXT")
                db.execSQL("ALTER TABLE `medicines` ADD COLUMN `stock` REAL")
                db.execSQL("ALTER TABLE `medicines` ADD COLUMN `refillAt` REAL")
            }
        }

        private val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `dose_logs` ADD COLUMN `alarmAt` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `dose_logs` ADD COLUMN `nextRingAt` INTEGER")
                db.execSQL("ALTER TABLE `dose_logs` ADD COLUMN `rings` INTEGER NOT NULL DEFAULT 0")
                // Doses recorded before this update get a deadline but never ring.
                db.execSQL("UPDATE `dose_logs` SET `alarmAt` = `scheduledAt` + 1800000")
            }
        }

        private val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `medicines` ADD COLUMN `genericName` TEXT")
                db.execSQL("ALTER TABLE `dose_logs` ADD COLUMN `undoneAt` INTEGER")
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `stock_entries` (" +
                        "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`medicineId` INTEGER NOT NULL, `at` INTEGER NOT NULL, " +
                        "`type` TEXT NOT NULL, `delta` REAL NOT NULL, `balanceAfter` REAL NOT NULL, " +
                        "`doseLogId` INTEGER, `note` TEXT)",
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_stock_entries_medicineId` ON `stock_entries` (`medicineId`)")
                // Stock already entered becomes the first line of each history.
                db.execSQL(
                    "INSERT INTO `stock_entries` (`medicineId`, `at`, `type`, `delta`, `balanceAfter`) " +
                        "SELECT `id`, `updatedAt`, 'INITIAL', `stock`, `stock` FROM `medicines` WHERE `stock` IS NOT NULL",
                )
            }
        }

        private val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `medicines` ADD COLUMN `personId` INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE `medicines` ADD COLUMN `isPaused` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `medicines` ADD COLUMN `expiryDate` INTEGER")
                db.execSQL("ALTER TABLE `medicines` ADD COLUMN `note` TEXT")
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `people` (" +
                        "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL)",
                )
                // Everything so far belongs to the first person.
                db.execSQL("INSERT INTO `people` (`id`, `name`) VALUES (1, '')")
            }
        }

        private val FIRST_PERSON = object : RoomDatabase.Callback() {
            override fun onCreate(db: SupportSQLiteDatabase) {
                db.execSQL("INSERT INTO `people` (`id`, `name`) VALUES (1, '')")
            }
        }

        fun create(context: Context): AppDatabase =
            Room.databaseBuilder(
                context.applicationContext,
                AppDatabase::class.java,
                "medreminder.db",
            ).addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6)
                .addCallback(FIRST_PERSON)
                .build()
    }
}
