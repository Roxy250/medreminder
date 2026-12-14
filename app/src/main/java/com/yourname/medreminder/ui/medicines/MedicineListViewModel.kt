package com.yourname.medreminder.ui.medicines

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.yourname.medreminder.MedReminderApp
import com.yourname.medreminder.data.MedicineRepository
import com.yourname.medreminder.data.MedicineWithTimes
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn

class MedicineListViewModel(repository: MedicineRepository) : ViewModel() {
    /** null while loading, so the empty message does not flash on start. */
    val medicines: StateFlow<List<MedicineWithTimes>?> =
        repository.medicines.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val app = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as MedReminderApp
                MedicineListViewModel(app.medicineRepository)
            }
        }
    }
}
