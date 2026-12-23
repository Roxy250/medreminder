package com.yourname.medreminder.ui.medicines

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.yourname.medreminder.MedReminderApp
import com.yourname.medreminder.data.MedicineRepository
import com.yourname.medreminder.data.MedicineWithTimes
import com.yourname.medreminder.data.PeopleStore
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

class MedicineListViewModel(repository: MedicineRepository, people: PeopleStore) : ViewModel() {
    /** The chosen person's medicines. null while loading, so the empty message does not flash. */
    val medicines: StateFlow<List<MedicineWithTimes>?> =
        combine(repository.medicines, people.selectedId) { list, personId ->
            list.filter { it.medicine.personId == personId }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val app = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as MedReminderApp
                MedicineListViewModel(app.medicineRepository, app.people)
            }
        }
    }
}
