package com.yourname.medreminder.ui.today

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.yourname.medreminder.R
import com.yourname.medreminder.data.FoodNote
import com.yourname.medreminder.ui.common.PersonSwitcher
import com.yourname.medreminder.ui.common.ScreenHeader
import com.yourname.medreminder.ui.common.formatDate
import com.yourname.medreminder.ui.common.labelRes
import com.yourname.medreminder.ui.common.rememberTimeFormatter
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.TextStyle

private enum class Part(val titleRes: Int) {
    MORNING(R.string.time_morning),
    AFTERNOON(R.string.time_afternoon),
    NIGHT(R.string.time_night),
}

private fun partOf(minute: Int): Part = when {
    minute < 12 * 60 -> Part.MORNING
    minute < 17 * 60 -> Part.AFTERNOON
    else -> Part.NIGHT
}

@Composable
fun TodayScreen(
    onOpen: (Long) -> Unit,
    onMenu: (() -> Unit)?,
    viewModel: TodayViewModel = viewModel(factory = TodayViewModel.Factory),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val formatTime = rememberTimeFormatter()

    Scaffold { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = padding.calculateTopPadding() + 8.dp,
                bottom = padding.calculateBottomPadding() + 24.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "header") {
                ScreenHeader(
                    title = stringResource(R.string.today_title),
                    subtitle = if (state.loaded) formatDate(state.today) else null,
                ) {
                    PersonSwitcher()
                    if (onMenu != null) {
                        IconButton(onClick = onMenu) {
                            Icon(painterResource(R.drawable.ic_more), stringResource(R.string.nav_more))
                        }
                    }
                }
            }
            if (state.loaded) {
                item(key = "week") { WeekStrip(state.week) }
                if (state.doses.isEmpty()) {
                    item(key = "empty") {
                        Text(
                            text = stringResource(R.string.today_empty),
                            style = MaterialTheme.typography.bodyLarge,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth().padding(32.dp),
                        )
                    }
                }
                Part.entries.forEach { part ->
                    val group = state.doses.filter { partOf(it.minute) == part }
                    if (group.isNotEmpty()) {
                        item(key = "title-${part.name}") {
                            Text(
                                stringResource(part.titleRes),
                                style = MaterialTheme.typography.titleLarge,
                                modifier = Modifier.padding(top = 8.dp),
                            )
                        }
                        items(group, key = { it.key }) { dose ->
                            DoseCard(
                                dose = dose,
                                time = formatTime(dose.minute),
                                onOpen = { onOpen(dose.medicine.id) },
                                onConfirm = { dose.logId?.let(viewModel::confirm) },
                                onNotGiven = { dose.logId?.let(viewModel::notGiven) },
                                onRedo = { dose.logId?.let(viewModel::givenAfterAll) },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WeekStrip(week: List<WeekDay>) {
    val locale = LocalConfiguration.current.locales[0]
    val colors = MaterialTheme.colorScheme
    Card(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = 14.dp, horizontal = 8.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
        ) {
            week.forEach { day ->
                val name = DayOfWeek.from(LocalDate.ofEpochDay(day.epochDay)).getDisplayName(TextStyle.SHORT, locale)
                val description = stringResource(
                    when (day.state) {
                        DayState.NONE -> R.string.week_none
                        DayState.CONFIRMED -> R.string.week_confirmed
                        DayState.ASSUMED -> R.string.week_assumed
                        DayState.MISSED -> R.string.week_missed
                    },
                    name,
                )
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.semantics { contentDescription = description },
                ) {
                    Text(name, style = MaterialTheme.typography.labelMedium, maxLines = 1)
                    val (fill, line) = when (day.state) {
                        DayState.CONFIRMED -> colors.primary to colors.primary
                        DayState.ASSUMED -> colors.primaryContainer to colors.primary
                        DayState.MISSED -> colors.errorContainer to colors.error
                        DayState.NONE -> colors.surface to colors.outlineVariant
                    }
                    Surface(
                        shape = CircleShape,
                        color = fill,
                        border = BorderStroke(2.dp, line),
                        modifier = Modifier.size(28.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            if (day.state == DayState.CONFIRMED) {
                                Icon(
                                    painterResource(R.drawable.ic_check),
                                    contentDescription = null,
                                    tint = colors.onPrimary,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DoseCard(
    dose: DoseItem,
    time: String,
    onOpen: () -> Unit,
    onConfirm: () -> Unit,
    onNotGiven: () -> Unit,
    onRedo: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val medicine = dose.medicine
    val container = when (dose.status) {
        DoseStatus.UPCOMING -> colors.surfaceContainerLow
        DoseStatus.ASSUMED -> colors.surfaceContainerHigh
        DoseStatus.CONFIRMED -> colors.primaryContainer
        DoseStatus.NOT_GIVEN -> colors.errorContainer
    }
    val content = when (dose.status) {
        DoseStatus.CONFIRMED -> colors.onPrimaryContainer
        DoseStatus.NOT_GIVEN -> colors.onErrorContainer
        else -> colors.onSurface
    }
    Card(
        onClick = onOpen,
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = container, contentColor = content),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(time, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                if (dose.status == DoseStatus.CONFIRMED) {
                    Icon(painterResource(R.drawable.ic_check), contentDescription = null)
                }
            }
            Text(
                text = listOf(medicine.name, medicine.strength).filter { it.isNotBlank() }.joinToString(" "),
                style = MaterialTheme.typography.titleLarge,
            )
            Text(medicine.dose, style = MaterialTheme.typography.bodyLarge)
            if (medicine.foodNote != FoodNote.NONE) {
                Text(stringResource(medicine.foodNote.labelRes), style = MaterialTheme.typography.bodyMedium)
            }
            Text(
                stringResource(
                    when (dose.status) {
                        DoseStatus.UPCOMING -> R.string.dose_upcoming
                        DoseStatus.ASSUMED -> R.string.dose_assumed
                        DoseStatus.CONFIRMED -> R.string.dose_confirmed
                        DoseStatus.NOT_GIVEN -> R.string.dose_not_given
                    },
                ),
                style = MaterialTheme.typography.bodyMedium,
            )
            when (dose.status) {
                DoseStatus.UPCOMING -> Unit
                DoseStatus.ASSUMED -> Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Button(onClick = onConfirm, modifier = Modifier.weight(1f).heightIn(min = 56.dp)) {
                        Text(stringResource(R.string.confirm_given))
                    }
                    OutlinedButton(onClick = onNotGiven, modifier = Modifier.weight(1f).heightIn(min = 56.dp)) {
                        Text(stringResource(R.string.not_given))
                    }
                }
                DoseStatus.CONFIRMED -> TextButton(onClick = onNotGiven, modifier = Modifier.heightIn(min = 56.dp)) {
                    Text(stringResource(R.string.not_given))
                }
                DoseStatus.NOT_GIVEN -> Button(
                    onClick = onRedo,
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp).heightIn(min = 56.dp),
                ) {
                    Text(stringResource(R.string.given_after_all))
                }
            }
        }
    }
}
