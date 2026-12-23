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
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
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
import com.yourname.medreminder.ui.common.PersonSwitcher
import com.yourname.medreminder.ui.common.ScreenHeader
import com.yourname.medreminder.ui.common.daysLeftText
import com.yourname.medreminder.ui.common.expiryText
import com.yourname.medreminder.ui.common.formatAmount
import com.yourname.medreminder.ui.common.formatDate
import com.yourname.medreminder.ui.common.isExpiringSoon
import com.yourname.medreminder.ui.common.labelRes
import com.yourname.medreminder.ui.common.rememberTimeFormatter
import java.time.LocalDate

@Composable
fun MedicineListScreen(
    onAdd: () -> Unit,
    onOpen: (Long) -> Unit,
    viewModel: MedicineListViewModel = viewModel(factory = MedicineListViewModel.Factory),
) {
    val medicines by viewModel.medicines.collectAsStateWithLifecycle()
    var today by remember { mutableStateOf(LocalDate.now().toEpochDay()) }
    LifecycleResumeEffect(Unit) {
        today = LocalDate.now().toEpochDay()
        onPauseOrDispose { }
    }

    Scaffold(
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = onAdd,
                icon = { Icon(painterResource(R.drawable.ic_add), contentDescription = null) },
                text = { Text(stringResource(R.string.add_medicine)) },
            )
        },
    ) { padding ->
        val list = medicines
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            // Extra space at the end so the add button never covers the last card.
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = padding.calculateTopPadding() + 8.dp,
                bottom = padding.calculateBottomPadding() + 112.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "header") {
                ScreenHeader(title = stringResource(R.string.medicines_title)) { PersonSwitcher() }
            }
            if (list != null && list.isEmpty()) {
                item(key = "empty") {
                    Text(
                        text = stringResource(R.string.medicines_empty),
                        style = MaterialTheme.typography.bodyLarge,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth().padding(32.dp),
                    )
                }
            }
            items(list.orEmpty(), key = { "medicine-${it.medicine.id}" }) { item ->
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
    val resources = LocalContext.current.resources
    val locale = LocalConfiguration.current.locales[0]
    val stock = medicine.stock
    val form = medicine.doseForm
    val days = item.daysOfStockLeft()
    val low = !medicine.isPaused && stock != null && (medicine.isLowStock || (days != null && days <= 3))
    val colors = MaterialTheme.colorScheme

    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        colors = if (low) {
            CardDefaults.cardColors(containerColor = colors.errorContainer, contentColor = colors.onErrorContainer)
        } else {
            CardDefaults.cardColors(containerColor = colors.surfaceContainerLow)
        },
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = listOf(medicine.name, medicine.strength).filter { it.isNotBlank() }.joinToString(" "),
                style = MaterialTheme.typography.titleLarge,
            )
            medicine.genericName?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
            Text(medicine.dose, style = MaterialTheme.typography.bodyLarge)
            if (medicine.isPaused) {
                Text(
                    stringResource(R.string.paused_label),
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.tertiary,
                )
            } else {
                Text(
                    text = item.sortedMinutes.joinToString("   ") { formatTime(it) },
                    style = MaterialTheme.typography.titleMedium,
                    color = if (low) colors.onErrorContainer else colors.primary,
                )
            }
            if (medicine.foodNote != FoodNote.NONE) {
                Text(stringResource(medicine.foodNote.labelRes), style = MaterialTheme.typography.bodyMedium)
            }
            if (stock != null && form != null) {
                val left = if (stock <= 0.0) {
                    stringResource(R.string.stock_out)
                } else {
                    stringResource(R.string.stock_left, formatAmount(resources, stock, form))
                }
                Text(
                    text = if (low) stringResource(R.string.stock_buy, left) else left,
                    style = MaterialTheme.typography.titleMedium,
                )
                if (days != null && stock > 0.0) {
                    Text(daysLeftText(resources, days), style = MaterialTheme.typography.bodyMedium)
                }
            }
            val expiry = medicine.expiryDate
            if (expiry != null) {
                Text(
                    text = expiryText(resources, expiry, today, locale),
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (isExpiringSoon(expiry, today)) colors.error else colors.onSurfaceVariant,
                )
            }
            when {
                end != null && end < today ->
                    Text(
                        text = stringResource(R.string.status_ended, formatDate(end)),
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.error,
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
