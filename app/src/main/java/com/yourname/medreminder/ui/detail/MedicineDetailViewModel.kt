package com.yourname.medreminder.ui.detail

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.yourname.medreminder.MedReminderApp
import com.yourname.medreminder.data.DoseLog
import com.yourname.medreminder.data.MedicineRepository
import com.yourname.medreminder.data.MedicineWithTimes
import com.yourname.medreminder.data.StockDao
import com.yourname.medreminder.data.StockEntry
import com.yourname.medreminder.reminder.DoseScheduler
import com.yourname.medreminder.ui.navigation.Routes
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class DetailState(val loaded: Boolean = false, val item: MedicineWithTimes? = null)

class MedicineDetailViewModel(
    repository: MedicineRepository,
    stockDao: StockDao,
    private val scheduler: DoseScheduler,
    savedStateHandle: SavedStateHandle,
) : ViewModel() {
    private val id: Long = savedStateHandle[Routes.ARG_ID] ?: 0L

    val state: StateFlow<DetailState> = repository.observe(id)
        .map { DetailState(loaded = true, item = it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DetailState())

    val history: StateFlow<List<StockEntry>> = stockDao.observeHistory(id)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val recentDoses: StateFlow<List<DoseLog>> = stockDao.observeRecentDoses(id)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun confirmGiven(logId: Long) {
        viewModelScope.launch { scheduler.markGiven(logId) }
    }

    fun notGiven(logId: Long) {
        viewModelScope.launch { scheduler.markNotGiven(logId) }
    }

    fun givenAfterAll(logId: Long) {
        viewModelScope.launch { scheduler.markGivenAfterAll(logId) }
    }

    fun addStock(amount: Double) {
        viewModelScope.launch { scheduler.addStock(id, amount) }
    }

    fun setPaused(paused: Boolean) {
        viewModelScope.launch { scheduler.setPaused(id, paused) }
    }

    fun countStock(counted: Double) {
        viewModelScope.launch { scheduler.countStock(id, counted) }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val app = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as MedReminderApp
                MedicineDetailViewModel(app.medicineRepository, app.stockDao, app.scheduler, createSavedStateHandle())
            }
        }
    }
}
