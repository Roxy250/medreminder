package com.yourname.medreminder

import android.app.Application
import com.yourname.medreminder.data.AppDatabase
import com.yourname.medreminder.data.MedicineRepository
import com.yourname.medreminder.data.PeopleStore
import com.yourname.medreminder.data.UiPrefs
import com.yourname.medreminder.reminder.DoseNotifier
import com.yourname.medreminder.reminder.DoseScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

/** Holds app-wide objects. Manual wiring keeps the app small (no DI library). */
class MedReminderApp : Application() {
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private val database by lazy { AppDatabase.create(this) }
    val medicineRepository by lazy { MedicineRepository(database.medicineDao(), database.stockDao()) }
    val doseLogDao by lazy { database.doseLogDao() }
    val stockDao by lazy { database.stockDao() }
    val backupDao by lazy { database.backupDao() }
    val prefs by lazy { UiPrefs(this) }
    val people by lazy { PeopleStore(database.personDao(), prefs) }
    val notifier by lazy { DoseNotifier(this) }
    val scheduler by lazy {
        DoseScheduler(this, database.medicineDao(), database.doseLogDao(), database.stockDao(), notifier)
    }

    override fun onCreate() {
        super.onCreate()
        notifier.createChannel()
    }
}
