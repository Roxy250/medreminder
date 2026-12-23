package com.yourname.medreminder.ui.history

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.yourname.medreminder.MedReminderApp
import com.yourname.medreminder.data.DoseLogDao
import com.yourname.medreminder.data.MedicineRepository
import com.yourname.medreminder.data.PeopleStore
import java.time.LocalDate
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

enum class LogStatus { GIVEN, LATE, NOT_GIVEN, ASSUMED }

data class LogItem(val id: Long, val minute: Int, val name: String, val dose: String, val status: LogStatus)

data class LogDay(val date: Long, val items: List<LogItem>)

data class HistoryState(val loaded: Boolean = false, val days: List<LogDay> = emptyList())

/** A confirmed dose more than this long after its time counts as late. */
private const val LATE_MILLIS = 30 * 60_000L
private const val DAYS = 30L

class HistoryViewModel(
    repository: MedicineRepository,
    logs: DoseLogDao,
    people: PeopleStore,
) : ViewModel() {
    val state: StateFlow<HistoryState> = combine(
        repository.medicines,
        people.selectedId,
        logs.observeSince(LocalDate.now().toEpochDay() - DAYS + 1),
    ) { medicines, personId, recent ->
        val mine = medicines.filter { it.medicine.personId == personId }.map { it.medicine.id }.toSet()
        val days = recent
            .filter { it.medicineId in mine }
            .sortedWith(compareByDescending<com.yourname.medreminder.data.DoseLog> { it.scheduledAt })
            .groupBy { it.date }
            .map { (date, items) ->
                LogDay(
                    date,
                    items.map { log ->
                        val status = when {
                            log.undoneAt != null -> LogStatus.NOT_GIVEN
                            log.givenAt == null -> LogStatus.ASSUMED
                            log.givenAt - log.scheduledAt > LATE_MILLIS -> LogStatus.LATE
                            else -> LogStatus.GIVEN
                        }
                        LogItem(log.id, log.minuteOfDay, log.medicineName, log.dose, status)
                    },
                )
            }
        HistoryState(loaded = true, days = days)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HistoryState())

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val app = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as MedReminderApp
                HistoryViewModel(app.medicineRepository, app.doseLogDao, app.people)
            }
        }
    }
}
