package com.yourname.medreminder

import android.app.Application
import com.yourname.medreminder.data.AppDatabase
import com.yourname.medreminder.data.MedicineRepository

/** Holds app-wide objects. Manual wiring keeps the app small (no DI library). */
class MedReminderApp : Application() {
    private val database by lazy { AppDatabase.create(this) }
    val medicineRepository by lazy { MedicineRepository(database.medicineDao()) }
}
