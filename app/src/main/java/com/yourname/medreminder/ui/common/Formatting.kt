package com.yourname.medreminder.ui.common

import android.text.format.DateFormat
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.yourname.medreminder.R
import com.yourname.medreminder.data.FoodNote
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/** Re-read on resume, so changing the phone's 12/24-hour setting takes effect. */
@Composable
fun rememberIs24Hour(): Boolean {
    val context = LocalContext.current
    var is24Hour by remember { mutableStateOf(DateFormat.is24HourFormat(context)) }
    LifecycleResumeEffect(context) {
        is24Hour = DateFormat.is24HourFormat(context)
        onPauseOrDispose { }
    }
    return is24Hour
}

@Composable
fun rememberTimeFormatter(): (Int) -> String {
    val is24Hour = rememberIs24Hour()
    val locale = LocalConfiguration.current.locales[0]
    return remember(is24Hour, locale) {
        val pattern = DateFormat.getBestDateTimePattern(locale, if (is24Hour) "Hm" else "hm")
        val formatter = DateTimeFormatter.ofPattern(pattern, locale)
        val format: (Int) -> String = { minutes ->
            LocalTime.of(minutes / 60, minutes % 60).format(formatter)
        }
        format
    }
}

@Composable
fun formatDate(epochDay: Long): String {
    val locale = LocalConfiguration.current.locales[0]
    return LocalDate.ofEpochDay(epochDay)
        .format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale))
}

@get:StringRes
val FoodNote.labelRes: Int
    get() = when (this) {
        FoodNote.NONE -> R.string.food_none
        FoodNote.BEFORE_FOOD -> R.string.food_before
        FoodNote.WITH_FOOD -> R.string.food_with
        FoodNote.AFTER_FOOD -> R.string.food_after
        FoodNote.EMPTY_STOMACH -> R.string.food_empty_stomach
    }
