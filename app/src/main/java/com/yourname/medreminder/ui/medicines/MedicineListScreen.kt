package com.yourname.medreminder.ui.medicines

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.yourname.medreminder.R
import com.yourname.medreminder.data.FoodNote
import com.yourname.medreminder.data.MedicineWithTimes
import com.yourname.medreminder.ui.common.formatAmount
import com.yourname.medreminder.ui.common.formatDate
import com.yourname.medreminder.ui.common.labelRes
import com.yourname.medreminder.ui.common.rememberTimeFormatter
import java.time.LocalDate

private const val DUE_VISIBLE_MILLIS = 12 * 60 * 60 * 1000L

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MedicineListScreen(
    onAdd: () -> Unit,
    onOpen: (Long) -> Unit,
    viewModel: MedicineListViewModel = viewModel(factory = MedicineListViewModel.Factory),
) {
    val medicines by viewModel.medicines.collectAsStateWithLifecycle()
    val pending by viewModel.pending.collectAsStateWithLifecycle()
    var now by remember { mutableStateOf(System.currentTimeMillis()) }
    var today by remember { mutableStateOf(LocalDate.now().toEpochDay()) }
    LifecycleResumeEffect(Unit) {
        today = LocalDate.now().toEpochDay()
        now = System.currentTimeMillis()
        onPauseOrDispose { }
    }

    Scaffold(
        topBar = { TopAppBar(title = { Text(stringResource(R.string.medicines_title)) }) },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = onAdd,
                icon = { Icon(painterResource(R.drawable.ic_add), contentDescription = null) },
                text = { Text(stringResource(R.string.add_medicine)) },
            )
        },
    ) { padding ->
        val list = medicines ?: return@Scaffold
        val due = pending.filter { it.scheduledAt > now - DUE_VISIBLE_MILLIS }.sortedBy { it.scheduledAt }
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            // Extra space so the add button never covers the last card.
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 112.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "permissions") { PermissionCards() }
            items(due, key = { "due-${it.id}" }) { log ->
                DueCard(log, onGiven = { viewModel.markGiven(log.id) })
            }
            if (list.isEmpty()) {
                item(key = "empty") {
                    Text(
                        text = stringResource(R.string.medicines_empty),
                        style = MaterialTheme.typography.bodyLarge,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth().padding(32.dp),
                    )
                }
            }
            items(list, key = { "medicine-${it.medicine.id}" }) { item ->
                MedicineCard(item, today, onClick = { onOpen(item.medicine.id) })
            }
        }
    }
}

@Composable
private fun MedicineCard(item: MedicineWithTimes, today: Long, onClick: () -> Unit) {
    val medicine = item.medicine
    val formatTime = rememberTimeFormatter()
    val end = medicine.endDate

    Card(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = listOf(medicine.name, medicine.strength)
                    .filter { it.isNotBlank() }
                    .joinToString(" "),
                style = MaterialTheme.typography.titleLarge,
            )
            Text(medicine.dose, style = MaterialTheme.typography.bodyLarge)
            Text(
                text = item.sortedMinutes.joinToString("   ") { formatTime(it) },
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary,
            )
            if (medicine.foodNote != FoodNote.NONE) {
                Text(stringResource(medicine.foodNote.labelRes), style = MaterialTheme.typography.bodyMedium)
            }
            val stock = medicine.stock
            val form = medicine.doseForm
            if (stock != null && form != null) {
                val left = stringResource(
                    R.string.stock_left,
                    formatAmount(LocalContext.current.resources, stock, form),
                )
                Text(
                    text = if (medicine.isLowStock) stringResource(R.string.stock_buy, left) else left,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (medicine.isLowStock) MaterialTheme.colorScheme.error else Color.Unspecified,
                )
            }
            when {
                end != null && end < today ->
                    Text(
                        text = stringResource(R.string.status_ended, formatDate(end)),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error,
                    )
                medicine.startDate > today ->
                    Text(
                        text = stringResource(R.string.status_starts, formatDate(medicine.startDate)),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                end != null ->
                    Text(
                        text = stringResource(R.string.status_until, formatDate(end)),
                        style = MaterialTheme.typography.bodyMedium,
                    )
            }
        }
    }
}
