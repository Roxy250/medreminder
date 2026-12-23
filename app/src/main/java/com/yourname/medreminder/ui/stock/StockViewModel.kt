package com.yourname.medreminder.ui.stock

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.yourname.medreminder.MedReminderApp
import com.yourname.medreminder.data.MedicineRepository
import com.yourname.medreminder.data.MedicineWithTimes
import com.yourname.medreminder.data.PeopleStore
import com.yourname.medreminder.reminder.DoseScheduler
import java.time.LocalDate
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class StockRow(
    val item: MedicineWithTimes,
    /** Blank when the person has no name; the screen shows "Main person". */
    val personName: String,
    val days: Int?,
)

data class StockState(
    val loaded: Boolean = false,
    val today: Long = 0,
    val multiplePeople: Boolean = false,
    val buy: List<StockRow> = emptyList(),
    val other: List<StockRow> = emptyList(),
)

/** Buy when the buy-reminder level is reached, a week or less is left, or the pack expires within 30 days. */
private const val BUY_DAYS = 7

class StockViewModel(
    repository: MedicineRepository,
    people: PeopleStore,
    private val scheduler: DoseScheduler,
) : ViewModel() {
    val state: StateFlow<StockState> = combine(repository.medicines, people.people) { medicines, persons ->
        val today = LocalDate.now().toEpochDay()
        val names = persons.associate { it.id to it.name }
        val rows = medicines.map { StockRow(it, names[it.medicine.personId].orEmpty(), it.daysOfStockLeft()) }
        val (buy, other) = rows.partition { row ->
            val medicine = row.item.medicine
            val lowStock = medicine.stock != null &&
                (medicine.isLowStock || (row.days != null && row.days <= BUY_DAYS))
            val expiring = medicine.expiryDate != null && medicine.expiryDate - today <= 30
            !medicine.isPaused && (lowStock || expiring)
        }
        StockState(
            loaded = true,
            today = today,
            multiplePeople = persons.size > 1,
            buy = buy.sortedBy { it.days ?: Int.MAX_VALUE },
            other = other.sortedBy { it.item.medicine.name.lowercase() },
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), StockState())

    fun addStock(medicineId: Long, amount: Double) {
        viewModelScope.launch { scheduler.addStock(medicineId, amount) }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val app = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as MedReminderApp
                StockViewModel(app.medicineRepository, app.people, app.scheduler)
            }
        }
    }
}
