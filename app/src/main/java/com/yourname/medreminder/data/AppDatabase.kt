package com.yourname.medreminder.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

// Never use destructive migration: losing medicines would mean missed doses.
@Database(entities = [Medicine::class, DoseTime::class, DoseLog::class], version = 3, exportSchema = true)
abstract class AppDatabase : RoomDatabase() {
    abstract fun medicineDao(): MedicineDao
    abstract fun doseLogDao(): DoseLogDao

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

        fun create(context: Context): AppDatabase =
            Room.databaseBuilder(
                context.applicationContext,
                AppDatabase::class.java,
                "medreminder.db",
            ).addMigrations(MIGRATION_1_2, MIGRATION_2_3).build()
    }
}
