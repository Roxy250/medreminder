package com.yourname.medreminder.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.uiStore by preferencesDataStore("ui")
private val PERSON = longPreferencesKey("person_id")
private val SIMPLE = booleanPreferencesKey("simple_mode")
private val REMINDERS = booleanPreferencesKey("reminders_on")

/** Small on-device choices: who is shown, and whether simple mode is on. */
class UiPrefs(private val context: Context) {
    val personId: Flow<Long> = context.uiStore.data.map { it[PERSON] ?: 1L }
    val simpleMode: Flow<Boolean> = context.uiStore.data.map { it[SIMPLE] ?: false }

    val remindersOn: Flow<Boolean> = context.uiStore.data.map { it[REMINDERS] ?: false }

    suspend fun setRemindersOn(on: Boolean) {
        context.uiStore.edit { it[REMINDERS] = on }
    }

    suspend fun setPerson(id: Long) {
        context.uiStore.edit { it[PERSON] = id }
    }

    suspend fun setSimpleMode(on: Boolean) {
        context.uiStore.edit { it[SIMPLE] = on }
    }
}
