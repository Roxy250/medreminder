package com.yourname.medreminder.ui.common

import android.content.res.Resources
import android.text.format.DateFormat
import androidx.annotation.PluralsRes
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
import com.yourname.medreminder.data.DoseForm
import com.yourname.medreminder.data.FoodNote
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale
import kotlin.math.abs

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
fun formatDate(epochDay: Long): String = formatDateText(epochDay, LocalConfiguration.current.locales[0])

fun formatDateText(epochDay: Long, locale: Locale): String =
    LocalDate.ofEpochDay(epochDay)
        .format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale))

/** "Expires on 3 Mar 2027" or "Expired on 3 Mar 2026". */
fun expiryText(resources: Resources, expiryDate: Long, today: Long, locale: Locale): String =
    resources.getString(
        if (expiryDate < today) R.string.expired_on else R.string.expires_on,
        formatDateText(expiryDate, locale),
    )

/** Expired, or expiring within 30 days. */
fun isExpiringSoon(expiryDate: Long?, today: Long): Boolean = expiryDate != null && expiryDate - today <= 30

/** 1.0 becomes "1", 0.5 stays "0.5". */
fun formatNumber(value: Double): String =
    BigDecimal.valueOf(value).setScale(3, RoundingMode.HALF_UP).stripTrailingZeros().toPlainString()

/** For example "1 tablet", "0.5 tablets" or "5 ml". */
fun formatAmount(resources: Resources, amount: Double, form: DoseForm): String =
    resources.getQuantityString(form.pluralRes, if (amount == 1.0) 1 else 2, formatNumber(amount))

/** For example "+2 tablets" or "\u22122 tablets". */
fun formatSignedAmount(resources: Resources, delta: Double, form: DoseForm): String {
    val text = formatAmount(resources, abs(delta), form)
    return when {
        delta > 0 -> "+$text"
        delta < 0 -> "\u2212$text"
        else -> text
    }
}

fun daysLeftText(resources: Resources, days: Int): String =
    if (days <= 0) {
        resources.getString(R.string.days_left_less)
    } else {
        resources.getQuantityString(R.plurals.days_left, days, days)
    }

@get:PluralsRes
val DoseForm.pluralRes: Int
    get() = when (this) {
        DoseForm.TABLET -> R.plurals.form_tablet
        DoseForm.CAPSULE -> R.plurals.form_capsule
        DoseForm.ML -> R.plurals.form_ml
        DoseForm.DROP -> R.plurals.form_drop
        DoseForm.PUFF -> R.plurals.form_puff
        DoseForm.UNIT -> R.plurals.form_unit
    }

@get:StringRes
val DoseForm.nameRes: Int
    get() = when (this) {
        DoseForm.TABLET -> R.string.form_name_tablet
        DoseForm.CAPSULE -> R.string.form_name_capsule
        DoseForm.ML -> R.string.form_name_ml
        DoseForm.DROP -> R.string.form_name_drop
        DoseForm.PUFF -> R.string.form_name_puff
        DoseForm.UNIT -> R.string.form_name_unit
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
