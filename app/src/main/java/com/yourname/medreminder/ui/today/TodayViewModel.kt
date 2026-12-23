package com.yourname.medreminder.ui.today

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.yourname.medreminder.MedReminderApp
import com.yourname.medreminder.data.DoseLogDao
import com.yourname.medreminder.data.Medicine
import com.yourname.medreminder.data.MedicineRepository
import com.yourname.medreminder.data.MedicineWithTimes
import com.yourname.medreminder.data.PeopleStore
import com.yourname.medreminder.data.DoseLog
import com.yourname.medreminder.reminder.DoseScheduler
import com.yourname.medreminder.reminder.Schedule
import com.yourname.medreminder.reminder.occurrences
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class DoseStatus { UPCOMING, ASSUMED, CONFIRMED, NOT_GIVEN }

enum class DayState { NONE, CONFIRMED, ASSUMED, MISSED }

data class DoseItem(
    val key: String,
    val medicine: Medicine,
    val minute: Int,
    val logId: Long?,
    val status: DoseStatus,
)

data class WeekDay(val epochDay: Long, val state: DayState)

data class TodayState(
    val loaded: Boolean = false,
    val today: Long = 0,
    val doses: List<DoseItem> = emptyList(),
    val week: List<WeekDay> = emptyList(),
)

class TodayViewModel(
    repository: MedicineRepository,
    logs: DoseLogDao,
    people: PeopleStore,
    private val scheduler: DoseScheduler,
) : ViewModel() {
    // While this screen is open: record doses that fell due, every half minute.
    private val ticker = flow {
        while (true) {
            scheduler.sync()
            emit(System.currentTimeMillis())
            delay(30_000)
        }
    }.shareIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), replay = 1)

    @OptIn(ExperimentalCoroutinesApi::class)
    private val recentLogs = ticker
        .map { Instant.ofEpochMilli(it).atZone(ZoneId.systemDefault()).toLocalDate().toEpochDay() }
        .distinctUntilChanged()
        .flatMapLatest { logs.observeSince(it - 6) }

    val state: StateFlow<TodayState> =
        combine(repository.medicines, people.selectedId, recentLogs, ticker) { medicines, personId, recent, now ->
            build(medicines, personId, recent, now)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), TodayState())

    private fun build(
        medicines: List<MedicineWithTimes>,
        personId: Long,
        recent: List<DoseLog>,
        now: Long,
    ): TodayState {
        val zone = ZoneId.systemDefault()
        val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate().toEpochDay()
        val endOfDay = LocalDate.ofEpochDay(today + 1).atStartOfDay(zone).toInstant().toEpochMilli() - 1
        val mine = medicines.filter { it.medicine.personId == personId }
        val byId = mine.associateBy { it.medicine.id }
        val myLogs = recent.filter { it.medicineId in byId }

        val doses = ArrayList<DoseItem>()
        for (log in myLogs) {
            if (log.date != today) continue
            val medicine = byId.getValue(log.medicineId).medicine
            val status = when {
                log.undoneAt != null -> DoseStatus.NOT_GIVEN
                log.givenAt != null -> DoseStatus.CONFIRMED
                else -> DoseStatus.ASSUMED
            }
            doses += DoseItem("log-${log.id}", medicine, log.minuteOfDay, log.id, status)
        }
        for (item in mine) {
            val medicine = item.medicine
            if (medicine.isPaused) continue
            Schedule(medicine.startDate, medicine.endDate, item.sortedMinutes)
                .occurrences(now, endOfDay, zone)
                .filter { it.at >= medicine.updatedAt }
                .forEach { doses += DoseItem("next-${medicine.id}-${it.minuteOfDay}", medicine, it.minuteOfDay, null, DoseStatus.UPCOMING) }
        }
        doses.sortWith(compareBy<DoseItem>({ it.minute }, { it.medicine.name.lowercase() }))

        val week = (today - 6..today).map { day ->
            val dayLogs = myLogs.filter { it.date == day }
            val state = when {
                dayLogs.isEmpty() -> DayState.NONE
                dayLogs.any { it.undoneAt != null } -> DayState.MISSED
                dayLogs.all { it.givenAt != null } -> DayState.CONFIRMED
                else -> DayState.ASSUMED
            }
            WeekDay(day, state)
        }
        return TodayState(loaded = true, today = today, doses = doses, week = week)
    }

    fun confirm(logId: Long) {
        viewModelScope.launch { scheduler.markGiven(logId) }
    }

    fun notGiven(logId: Long) {
        viewModelScope.launch { scheduler.markNotGiven(logId) }
    }

    fun givenAfterAll(logId: Long) {
        viewModelScope.launch { scheduler.markGivenAfterAll(logId) }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val app = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as MedReminderApp
                TodayViewModel(app.medicineRepository, app.doseLogDao, app.people, app.scheduler)
            }
        }
    }
}
