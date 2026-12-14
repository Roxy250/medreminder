package com.yourname.medreminder.ui.medicines

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.yourname.medreminder.MedReminderApp
import com.yourname.medreminder.data.DoseLog
import com.yourname.medreminder.data.DoseLogDao
import com.yourname.medreminder.reminder.DoseScheduler
import com.yourname.medreminder.data.MedicineRepository
import com.yourname.medreminder.data.MedicineWithTimes
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class MedicineListViewModel(
    repository: MedicineRepository,
    logs: DoseLogDao,
    private val scheduler: DoseScheduler,
) : ViewModel() {
    val pending: StateFlow<List<DoseLog>> =
        logs.observePending().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun markGiven(logId: Long) {
        viewModelScope.launch { scheduler.markGiven(logId) }
    }

    /** null while loading, so the empty message does not flash on start. */
    val medicines: StateFlow<List<MedicineWithTimes>?> =
        repository.medicines.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val app = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as MedReminderApp
                MedicineListViewModel(app.medicineRepository, app.doseLogDao, app.scheduler)
            }
        }
    }
}
