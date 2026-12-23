package com.yourname.medreminder.ui.edit

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.yourname.medreminder.MedReminderApp
import com.yourname.medreminder.data.DoseForm
import com.yourname.medreminder.data.FoodNote
import com.yourname.medreminder.data.Medicine
import com.yourname.medreminder.data.MedicineRepository
import com.yourname.medreminder.data.PeopleStore
import com.yourname.medreminder.reminder.DoseScheduler
import com.yourname.medreminder.ui.common.formatAmount
import com.yourname.medreminder.ui.common.formatNumber
import com.yourname.medreminder.ui.navigation.Routes
import java.time.LocalDate
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class MedicineForm(
    val name: String = "",
    val genericName: String = "",
    val strength: String = "",
    val strengthUnit: String = "mg",
    val amount: String = "",
    val doseForm: DoseForm = DoseForm.TABLET,
    val stock: String = "",
    val refillAt: String = "",
    val foodNote: FoodNote = FoodNote.NONE,
    val minutes: List<Int> = emptyList(),
    val startDate: Long = LocalDate.now().toEpochDay(),
    val endDate: Long? = null,
    val expiryDate: Long? = null,
    val note: String = "",
)

data class EditUiState(
    val isNew: Boolean,
    val loading: Boolean = true,
    val form: MedicineForm = MedicineForm(),
    val original: MedicineForm = MedicineForm(),
    val savedDose: String = "",
    val showErrors: Boolean = false,
    val busy: Boolean = false,
    val finished: Boolean = false,
) {
    val nameMissing get() = form.name.isBlank()
    val amountInvalid get() = parseNumber(form.amount).let { it == null || it <= 0 }
    val stockInvalid get() = form.stock.isNotBlank() && parseNumber(form.stock) == null
    val refillInvalid get() = form.refillAt.isNotBlank() && parseNumber(form.refillAt) == null
    val timesMissing get() = form.minutes.isEmpty()
    val endBeforeStart get() = form.endDate?.let { it < form.startDate } == true
    val isValid get() = !nameMissing && !amountInvalid && !timesMissing && !endBeforeStart &&
            !stockInvalid && !refillInvalid
    val hasChanges get() = form != original
}

fun parseNumber(text: String): Double? =
    text.trim().replace(',', '.').toDoubleOrNull()?.takeIf { it >= 0 && it.isFinite() }

private val STRENGTH = Regex("""^\s*([0-9]+(?:[.,][0-9]+)?)\s*(mg|mcg|g|ml|IU|%)\s*$""")

private fun Medicine.toForm(minutes: List<Int>): MedicineForm {
    val match = STRENGTH.find(strength)
    return MedicineForm(
        name = name,
        genericName = genericName.orEmpty(),
        // Text that is not "number unit" is kept exactly as typed, with no unit added.
        strength = match?.groupValues?.get(1) ?: strength,
        strengthUnit = match?.groupValues?.get(2) ?: if (strength.isBlank()) "mg" else "",
        amount = doseAmount?.let(::formatNumber).orEmpty(),
        doseForm = doseForm ?: DoseForm.TABLET,
        refillAt = refillAt?.let(::formatNumber).orEmpty(),
        foodNote = foodNote,
        minutes = minutes,
        startDate = startDate,
        endDate = endDate,
        expiryDate = expiryDate,
        note = note.orEmpty(),
    )
}

class EditMedicineViewModel(
    private val repository: MedicineRepository,
    private val scheduler: DoseScheduler,
    private val people: PeopleStore,
    private val describeDose: (Double, DoseForm) -> String,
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
            val form = found.medicine.toForm(found.sortedMinutes)
            _state.update {
                it.copy(loading = false, form = form, original = form, savedDose = found.medicine.dose)
            }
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
        val amount = parseNumber(form.amount) ?: return
        val strength = form.strength.trim()
        viewModelScope.launch {
            // Notify anything already due before the schedule changes.
            scheduler.sync()
            // Stock is never edited here. A starting amount is only for a new medicine.
            val selectedPerson = people.selectedId.first()
            val initialStock = if (id == 0L) parseNumber(form.stock) else null
            val medicine = base.copy(
                name = form.name.trim(),
                genericName = form.genericName.trim().ifEmpty { null },
                personId = if (existing == null) selectedPerson else base.personId,
                expiryDate = form.expiryDate,
                note = form.note.trim().ifEmpty { null },
                strength = if (strength.isEmpty() || form.strengthUnit.isEmpty()) {
                    strength
                } else {
                    "$strength ${form.strengthUnit}"
                },
                dose = describeDose(amount, form.doseForm),
                foodNote = form.foodNote,
                startDate = form.startDate,
                endDate = form.endDate,
                doseAmount = amount,
                doseForm = form.doseForm,
                refillAt = parseNumber(form.refillAt),
            )
            val savedId = repository.save(medicine, form.minutes)
            if (initialStock != null) repository.setInitialStock(savedId, initialStock)
            val saved = repository.get(savedId)?.medicine
            if (saved != null && !saved.isLowStock) scheduler.clearLowStock(savedId)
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
            scheduler.stopAlarmIfNothingDue()
            scheduler.sync()
            _state.update { it.copy(finished = true) }
        }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val app = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as MedReminderApp
                EditMedicineViewModel(
                    app.medicineRepository,
                    app.scheduler,
                    app.people,
                    { amount, form -> formatAmount(app.resources, amount, form) },
                    createSavedStateHandle(),
                )
            }
        }
    }
}
