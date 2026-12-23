package com.yourname.medreminder.ui.detail

import android.text.format.DateUtils
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.yourname.medreminder.R
import com.yourname.medreminder.data.DoseForm
import com.yourname.medreminder.data.DoseLog
import com.yourname.medreminder.data.StockEntry
import com.yourname.medreminder.data.StockEntryType
import com.yourname.medreminder.ui.common.AddStockDialog
import com.yourname.medreminder.ui.common.daysLeftText
import com.yourname.medreminder.ui.common.expiryText
import com.yourname.medreminder.ui.common.isExpiringSoon
import com.yourname.medreminder.ui.common.formatAmount
import com.yourname.medreminder.ui.common.formatSignedAmount
import com.yourname.medreminder.ui.common.labelRes
import com.yourname.medreminder.ui.common.rememberTimeFormatter
import com.yourname.medreminder.ui.edit.parseNumber
import java.time.LocalDate
import kotlin.math.abs

private val ButtonHeight = 56.dp
private const val SAME = 0.0005

@Composable
private fun whenText(millis: Long): String =
    DateUtils.formatDateTime(
        LocalContext.current,
        millis,
        DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_SHOW_TIME or DateUtils.FORMAT_ABBREV_ALL,
    )

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MedicineDetailScreen(
    onBack: () -> Unit,
    onEdit: () -> Unit,
    viewModel: MedicineDetailViewModel = viewModel(factory = MedicineDetailViewModel.Factory),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val history by viewModel.history.collectAsStateWithLifecycle()
    val recent by viewModel.recentDoses.collectAsStateWithLifecycle()
    var counting by rememberSaveable { mutableStateOf(false) }
    var adding by rememberSaveable { mutableStateOf(false) }
    val item = state.item

    // The medicine was deleted: leave this screen.
    LaunchedEffect(state.loaded, item == null) {
        if (state.loaded && item == null) onBack()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(item?.medicine?.name.orEmpty()) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(painterResource(R.drawable.ic_arrow_back), stringResource(R.string.back))
                    }
                },
                actions = {
                    TextButton(onClick = onEdit, enabled = item != null) { Text(stringResource(R.string.edit)) }
                },
            )
        },
    ) { padding ->
        if (item == null) return@Scaffold
        val medicine = item.medicine
        val resources = LocalContext.current.resources
        val form = medicine.doseForm ?: DoseForm.TABLET
        val stock = medicine.stock
        val days = item.daysOfStockLeft()
        val low = stock != null && (medicine.isLowStock || (days != null && days <= 3))
        val colors = MaterialTheme.colorScheme
        val formatTime = rememberTimeFormatter()
        val locale = LocalConfiguration.current.locales[0]
        val today = LocalDate.now().toEpochDay()
        val lastDose = recent.firstOrNull { it.undoneAt == null }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = if (low) {
                    CardDefaults.cardColors(containerColor = colors.errorContainer, contentColor = colors.onErrorContainer)
                } else {
                    CardDefaults.cardColors()
                },
            ) {
                Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(R.string.stock_section), style = MaterialTheme.typography.titleMedium)
                    if (stock == null) {
                        Text(stringResource(R.string.stock_not_tracked), style = MaterialTheme.typography.bodyLarge)
                    } else {
                        Text(
                            text = if (stock <= 0.0) {
                                stringResource(R.string.stock_out)
                            } else {
                                formatAmount(resources, stock, form)
                            },
                            style = MaterialTheme.typography.headlineMedium,
                        )
                        if (days != null && stock > 0.0) {
                            Text(daysLeftText(resources, days), style = MaterialTheme.typography.bodyLarge)
                        }
                        if (low) Text(stringResource(R.string.stock_low_warning), style = MaterialTheme.typography.bodyLarge)
                    }
                    Button(
                        onClick = { adding = true },
                        modifier = Modifier.fillMaxWidth().heightIn(min = ButtonHeight),
                    ) { Text(stringResource(R.string.add_stock_button)) }
                    OutlinedButton(
                        onClick = { counting = true },
                        modifier = Modifier.fillMaxWidth().heightIn(min = ButtonHeight),
                    ) { Text(stringResource(R.string.count_button)) }
                    if (lastDose != null) {
                        OutlinedButton(
                            onClick = { viewModel.notGiven(lastDose.id) },
                            modifier = Modifier.fillMaxWidth().heightIn(min = ButtonHeight),
                        ) { Text(stringResource(R.string.undo_last_dose, whenText(lastDose.scheduledAt))) }
                    }
                }
            }

            Card(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Detail(R.string.detail_brand, medicine.name)
                    Detail(R.string.detail_generic, medicine.genericName ?: stringResource(R.string.detail_none))
                    Detail(R.string.detail_strength, medicine.strength.ifBlank { stringResource(R.string.detail_none) })
                    Detail(R.string.detail_dose, medicine.dose)
                    Detail(
                        R.string.detail_frequency,
                        pluralStringResource(R.plurals.frequency_per_day, item.times.size, item.times.size),
                    )
                    Detail(R.string.detail_times, item.sortedMinutes.joinToString("   ") { formatTime(it) })
                    Detail(
                        R.string.section_food,
                        stringResource(medicine.foodNote.labelRes),
                    )
                    medicine.expiryDate?.let { expiry ->
                        Detail(R.string.detail_expiry, expiryText(resources, expiry, today, locale), warn = isExpiringSoon(expiry, today))
                    }
                    medicine.note?.let { Detail(R.string.detail_note, it) }
                    if (medicine.isPaused) Detail(R.string.detail_status, stringResource(R.string.paused_label))
                }
            }
            OutlinedButton(
                onClick = { viewModel.setPaused(!medicine.isPaused) },
                modifier = Modifier.fillMaxWidth().heightIn(min = ButtonHeight),
            ) {
                Text(stringResource(if (medicine.isPaused) R.string.resume_medicine else R.string.pause_medicine))
            }

            Text(stringResource(R.string.section_recent_doses), style = MaterialTheme.typography.titleMedium)
            Text(stringResource(R.string.doses_note), style = MaterialTheme.typography.bodyMedium)
            if (recent.isEmpty()) Text(stringResource(R.string.doses_empty), style = MaterialTheme.typography.bodyLarge)
            recent.forEach { log ->
                DoseRow(
                    log,
                    onConfirm = { viewModel.confirmGiven(log.id) },
                    onNotGiven = { viewModel.notGiven(log.id) },
                    onRedo = { viewModel.givenAfterAll(log.id) },
                )
            }

            Text(stringResource(R.string.section_history), style = MaterialTheme.typography.titleMedium)
            if (history.isEmpty()) Text(stringResource(R.string.history_empty), style = MaterialTheme.typography.bodyLarge)
            history.forEach { entry -> HistoryRow(entry, form) }
        }

        if (adding) {
            AddStockDialog(
                medicineName = medicine.name,
                form = form,
                onConfirm = { amount -> adding = false; viewModel.addStock(amount) },
                onDismiss = { adding = false },
            )
        }
        if (counting) {
            CountDialog(
                calculated = stock,
                form = form,
                onConfirm = { counted -> counting = false; viewModel.countStock(counted) },
                onDismiss = { counting = false },
            )
        }
    }
}

@Composable
private fun Detail(@androidx.annotation.StringRes label: Int, value: String, warn: Boolean = false) {
    Column {
        Text(stringResource(label), style = MaterialTheme.typography.bodyMedium)
        Text(
            value,
            style = MaterialTheme.typography.titleMedium,
            color = if (warn) MaterialTheme.colorScheme.error else Color.Unspecified,
        )
    }
}

@Composable
private fun DoseRow(log: DoseLog, onConfirm: () -> Unit, onNotGiven: () -> Unit, onRedo: () -> Unit) {
    val status = when {
        log.undoneAt != null -> R.string.dose_not_given
        log.givenAt != null -> R.string.dose_confirmed
        else -> R.string.dose_assumed
    }
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                stringResource(R.string.dose_row, whenText(log.scheduledAt), log.dose),
                style = MaterialTheme.typography.titleMedium,
            )
            Text(stringResource(status), style = MaterialTheme.typography.bodyLarge)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                when {
                    log.undoneAt != null ->
                        TextButton(onClick = onRedo, modifier = Modifier.heightIn(min = ButtonHeight)) {
                            Text(stringResource(R.string.given_after_all))
                        }
                    log.givenAt != null ->
                        TextButton(onClick = onNotGiven, modifier = Modifier.heightIn(min = ButtonHeight)) {
                            Text(stringResource(R.string.not_given))
                        }
                    else -> {
                        TextButton(onClick = onConfirm, modifier = Modifier.heightIn(min = ButtonHeight)) {
                            Text(stringResource(R.string.confirm_given))
                        }
                        TextButton(onClick = onNotGiven, modifier = Modifier.heightIn(min = ButtonHeight)) {
                            Text(stringResource(R.string.not_given))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HistoryRow(entry: StockEntry, form: DoseForm) {
    val resources = LocalContext.current.resources
    val matched = entry.type == StockEntryType.ADJUSTMENT && entry.delta == 0.0
    val label = when (entry.type) {
        StockEntryType.INITIAL -> R.string.history_initial
        StockEntryType.DOSE -> R.string.history_dose
        StockEntryType.DOSE_UNDONE -> R.string.history_undone
        StockEntryType.REFILL -> R.string.history_refill
        StockEntryType.ADJUSTMENT -> if (matched) R.string.history_matched else R.string.history_counted
    }
    val left = formatAmount(resources, entry.balanceAfter, form)
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(stringResource(label), style = MaterialTheme.typography.titleSmall)
        Text(
            text = if (matched || entry.type == StockEntryType.INITIAL) {
                stringResource(R.string.stock_left, left)
            } else {
                stringResource(R.string.history_balance, formatSignedAmount(resources, entry.delta, form), left)
            },
            style = MaterialTheme.typography.bodyLarge,
        )
        Text(whenText(entry.at), style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun CountDialog(calculated: Double?, form: DoseForm, onConfirm: (Double) -> Unit, onDismiss: () -> Unit) {
    val resources = LocalContext.current.resources
    var text by rememberSaveable { mutableStateOf("") }
    val counted = parseNumber(text)
    val same = counted != null && calculated != null && abs(counted - calculated) < SAME
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.count_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (calculated != null) {
                    Text(
                        stringResource(R.string.count_app, formatAmount(resources, calculated, form)),
                        style = MaterialTheme.typography.bodyLarge,
                    )
                }
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    label = { Text(stringResource(R.string.count_field)) },
                    isError = text.isNotBlank() && counted == null,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    textStyle = MaterialTheme.typography.bodyLarge,
                    singleLine = true,
                )
                if (counted != null && calculated != null) {
                    val difference = counted - calculated
                    Text(
                        text = when {
                            same -> stringResource(R.string.count_same)
                            difference > 0 ->
                                stringResource(R.string.count_more, formatAmount(resources, difference, form))
                            else ->
                                stringResource(R.string.count_less, formatAmount(resources, -difference, form))
                        },
                        style = MaterialTheme.typography.bodyLarge,
                    )
                }
                Text(stringResource(R.string.count_note), style = MaterialTheme.typography.bodyMedium)
            }
        },
        confirmButton = {
            TextButton(enabled = counted != null, onClick = { counted?.let(onConfirm) }) {
                Text(
                    when {
                        counted == null -> stringResource(R.string.count_save)
                        same -> stringResource(R.string.count_correct)
                        else -> stringResource(R.string.count_update, formatAmount(resources, counted, form))
                    },
                )
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}
