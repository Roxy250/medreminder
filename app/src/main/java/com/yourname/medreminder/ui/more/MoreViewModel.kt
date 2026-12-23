package com.yourname.medreminder.ui.more

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.yourname.medreminder.MedReminderApp
import com.yourname.medreminder.R
import com.yourname.medreminder.data.BackupDao
import com.yourname.medreminder.data.BackupJson
import com.yourname.medreminder.data.PeopleStore
import com.yourname.medreminder.data.Person
import com.yourname.medreminder.data.UiPrefs
import com.yourname.medreminder.reminder.DoseScheduler
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MoreViewModel(
    private val context: Context,
    private val people: PeopleStore,
    private val prefs: UiPrefs,
    private val backup: BackupDao,
    private val scheduler: DoseScheduler,
) : ViewModel() {
    val persons: StateFlow<List<Person>> =
        people.people.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val simpleMode: StateFlow<Boolean> =
        prefs.simpleMode.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    private val _message = MutableStateFlow<Int?>(null)

    /** A string resource to show after a backup, restore or blocked removal. */
    val message: StateFlow<Int?> = _message.asStateFlow()

    fun setSimpleMode(on: Boolean) {
        viewModelScope.launch { prefs.setSimpleMode(on) }
    }

    fun addPerson(name: String) {
        viewModelScope.launch { people.add(name) }
    }

    fun renamePerson(id: Long, name: String) {
        viewModelScope.launch { people.rename(id, name) }
    }

    fun removePerson(id: Long) {
        viewModelScope.launch {
            _message.value = if (people.delete(id)) null else R.string.person_remove_blocked
        }
    }

    fun export(uri: Uri) {
        viewModelScope.launch {
            _message.value = withContext(Dispatchers.IO) {
                runCatching {
                    val text = BackupJson.write(backup.snapshot())
                    context.contentResolver.openOutputStream(uri, "wt")!!.use { it.write(text.toByteArray()) }
                }.fold({ R.string.backup_saved }, { R.string.backup_failed })
            }
        }
    }

    fun restore(uri: Uri) {
        viewModelScope.launch {
            _message.value = withContext(Dispatchers.IO) {
                runCatching {
                    val text = context.contentResolver.openInputStream(uri)!!.use { it.readBytes().decodeToString() }
                    // Read everything first: a damaged file must not erase anything.
                    backup.restore(BackupJson.read(text))
                }.fold({ R.string.restore_done }, { R.string.restore_failed })
            }
            scheduler.sync()
        }
    }

    fun clearMessage() {
        _message.value = null
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val app = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as MedReminderApp
                MoreViewModel(app, app.people, app.prefs, app.backupDao, app.scheduler)
            }
        }
    }
}
