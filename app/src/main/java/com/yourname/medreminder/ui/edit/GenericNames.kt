package com.yourname.medreminder.ui.edit

import android.content.Context
import com.yourname.medreminder.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * A small list of common generic names, read from res/raw/generic_names.txt
 * (one name per line; lines starting with # are ignored). Add names there to
 * expand it. Suggestions only: any name can be typed instead.
 */
object GenericNames {
    @Volatile
    private var cache: List<String>? = null

    suspend fun load(context: Context): List<String> {
        cache?.let { return it }
        val names = withContext(Dispatchers.IO) {
            context.applicationContext.resources.openRawResource(R.raw.generic_names)
                .bufferedReader()
                .useLines { lines ->
                    lines.map { it.trim() }.filter { it.isNotEmpty() && !it.startsWith("#") }.toList()
                }
        }
        cache = names
        return names
    }

    /** Names starting with the text come first, then names containing it. */
    fun search(names: List<String>, query: String, limit: Int = 5): List<String> {
        val q = query.trim()
        if (q.length < 2) return emptyList()
        if (names.any { it.equals(q, ignoreCase = true) }) return emptyList()
        val starts = names.filter { it.startsWith(q, ignoreCase = true) }
        val contains = names.filter { !it.startsWith(q, ignoreCase = true) && it.contains(q, ignoreCase = true) }
        return (starts + contains).take(limit)
    }
}
