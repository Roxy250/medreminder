package com.yourname.medreminder.ui.edit

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.yourname.medreminder.MedReminderApp
import com.yourname.medreminder.data.FoodNote
import com.yourname.medreminder.data.Medicine
import com.yourname.medreminder.data.MedicineRepository
import com.yourname.medreminder.reminder.DoseScheduler
import com.yourname.medreminder.ui.navigation.Routes
import java.time.LocalDate
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class MedicineForm(
    val name: String = "",
    val strength: String = "",
    val dose: String = "",
    val foodNote: FoodNote = FoodNote.NONE,
    val minutes: List<Int> = emptyList(),
    val startDate: Long = LocalDate.now().toEpochDay(),
    val endDate: Long? = null,
)

data class EditUiState(
    val isNew: Boolean,
    val loading: Boolean = true,
    val form: MedicineForm = MedicineForm(),
    val original: MedicineForm = MedicineForm(),
    val showErrors: Boolean = false,
    val busy: Boolean = false,
    val finished: Boolean = false,
) {
    val nameMissing get() = form.name.isBlank()
    val doseMissing get() = form.dose.isBlank()
    val timesMissing get() = form.minutes.isEmpty()
    val endBeforeStart get() = form.endDate?.let { it < form.startDate } == true
    val isValid get() = !nameMissing && !doseMissing && !timesMissing && !endBeforeStart
    val hasChanges get() = form != original
}

class EditMedicineViewModel(
    private val repository: MedicineRepository,
    private val scheduler: DoseScheduler,
    savedStateHandle: SavedStateHandle,
) : ViewModel() {
    private val id: Long = savedStateHandle[Routes.ARG_ID] ?: 0L
    private var existing: Medicine? = null

    private val _state = MutableStateFlow(EditUiState(isNew = id == 0L))
    val state: StateFlow<EditUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            if (id == 0L) {
                _state.update { it.copy(loading = false) }
                return@launch
            }
            val found = repository.get(id)
            if (found == null) {
                _state.update { it.copy(finished = true) }
                return@launch
            }
            existing = found.medicine
            val form = with(found.medicine) {
                MedicineForm(name, strength, dose, foodNote, found.sortedMinutes, startDate, endDate)
            }
            _state.update { it.copy(loading = false, form = form, original = form) }
        }
    }

    fun edit(change: (MedicineForm) -> MedicineForm) =
        _state.update { it.copy(form = change(it.form)) }

    fun addTime(minute: Int) = edit { it.copy(minutes = (it.minutes + minute).distinct().sorted()) }

    fun removeTime(minute: Int) = edit { it.copy(minutes = it.minutes - minute) }

    fun save() {
        val current = _state.value
        if (current.busy || current.loading) return
        if (!current.isValid) {
            _state.update { it.copy(showErrors = true) }
            return
        }
        _state.update { it.copy(busy = true) }
        val form = current.form
        val base = existing ?: Medicine(
            name = "",
            strength = "",
            dose = "",
            foodNote = FoodNote.NONE,
            startDate = form.startDate,
            endDate = null,
        )
        viewModelScope.launch {
            // Notify anything already due before the schedule changes.
            scheduler.sync()
            repository.save(
                base.copy(
                    name = form.name.trim(),
                    strength = form.strength.trim(),
                    dose = form.dose.trim(),
                    foodNote = form.foodNote,
                    startDate = form.startDate,
                    endDate = form.endDate,
                ),
                form.minutes,
            )
            scheduler.sync()
            _state.update { it.copy(finished = true) }
        }
    }

    fun delete() {
        if (id == 0L || _state.value.busy) return
        _state.update { it.copy(busy = true) }
        viewModelScope.launch {
            scheduler.clearNotifications(id)
            repository.delete(id)
            scheduler.sync()
            _state.update { it.copy(finished = true) }
        }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val app = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as MedReminderApp
                EditMedicineViewModel(app.medicineRepository, app.scheduler, createSavedStateHandle())
            }
        }
    }
}
