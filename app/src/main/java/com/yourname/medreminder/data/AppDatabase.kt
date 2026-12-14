package com.yourname.medreminder.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

// Never use destructive migration: losing medicines would mean missed doses.
@Database(entities = [Medicine::class, DoseTime::class], version = 1, exportSchema = true)
abstract class AppDatabase : RoomDatabase() {
    abstract fun medicineDao(): MedicineDao

    companion object {
        fun create(context: Context): AppDatabase =
            Room.databaseBuilder(
                context.applicationContext,
                AppDatabase::class.java,
                "medreminder.db",
            ).build()
    }
}
