package com.yourname.medreminder.ui.stock

import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.yourname.medreminder.R
import com.yourname.medreminder.data.DoseForm
import com.yourname.medreminder.ui.common.AddStockDialog
import com.yourname.medreminder.ui.common.ScreenHeader
import com.yourname.medreminder.ui.common.daysLeftText
import com.yourname.medreminder.ui.common.expiryText
import com.yourname.medreminder.ui.common.formatAmount
import com.yourname.medreminder.ui.common.isExpiringSoon

@Composable
fun StockScreen(
    onOpen: (Long) -> Unit,
    viewModel: StockViewModel = viewModel(factory = StockViewModel.Factory),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val resources = context.resources
    val locale = LocalConfiguration.current.locales[0]
    var adding by rememberSaveable { mutableStateOf<Long?>(null) }
    val defaultPerson = stringResource(R.string.person_default)

    // The buy list as plain text, ready to send to family or take to the shop.
    fun describe(row: StockRow): String {
        val medicine = row.item.medicine
        val form = medicine.doseForm ?: DoseForm.TABLET
        val parts = ArrayList<String>()
        val stock = medicine.stock
        if (stock != null) {
            parts += if (stock <= 0.0) {
                resources.getString(R.string.stock_out)
            } else {
                resources.getString(R.string.stock_left, formatAmount(resources, stock, form))
            }
            row.days?.takeIf { stock > 0.0 }?.let { parts += daysLeftText(resources, it) }
        }
        val expiry = medicine.expiryDate
        if (expiry != null && isExpiringSoon(expiry, state.today)) {
            parts += expiryText(resources, expiry, state.today, locale)
        }
        val name = listOf(medicine.name, medicine.strength).filter { it.isNotBlank() }.joinToString(" ")
        val owner = if (state.multiplePeople) {
            resources.getString(R.string.share_person, row.personName.ifBlank { defaultPerson })
        } else {
            ""
        }
        return resources.getString(R.string.share_line, name + owner, parts.joinToString(", "))
    }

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
                ScreenHeader(title = stringResource(R.string.nav_stock)) {
                    if (state.buy.isNotEmpty()) {
                        val shareTitle = stringResource(R.string.share_title)
                        val text = shareTitle + "\n" + state.buy.joinToString("\n") { describe(it) }
                        IconButton(
                            onClick = {
                                val send = Intent(Intent.ACTION_SEND)
                                    .setType("text/plain")
                                    .putExtra(Intent.EXTRA_TEXT, text)
                                context.startActivity(Intent.createChooser(send, shareTitle))
                            },
                        ) {
                            Icon(painterResource(R.drawable.ic_share), stringResource(R.string.share_buy_list))
                        }
                    }
                }
            }
            if (state.loaded) {
                item(key = "buy-title") {
                    Text(stringResource(R.string.buy_soon), style = MaterialTheme.typography.titleLarge)
                }
                if (state.buy.isEmpty()) {
                    item(key = "buy-empty") {
                        Text(stringResource(R.string.buy_nothing), style = MaterialTheme.typography.bodyLarge)
                    }
                }
                items(state.buy, key = { "buy-${it.item.medicine.id}" }) { row ->
                    StockCard(row, state.today, state.multiplePeople, urgent = true, onOpen, onAdd = { adding = it })
                }
                if (state.other.isNotEmpty()) {
                    item(key = "other-title") {
                        Text(
                            stringResource(R.string.stock_others),
                            style = MaterialTheme.typography.titleLarge,
                            modifier = Modifier.padding(top = 8.dp),
                        )
                    }
                    items(state.other, key = { "other-${it.item.medicine.id}" }) { row ->
                        StockCard(row, state.today, state.multiplePeople, urgent = false, onOpen, onAdd = { adding = it })
                    }
                }
            }
        }
    }

    val target = (state.buy + state.other).firstOrNull { it.item.medicine.id == adding }
    if (target != null) {
        AddStockDialog(
            medicineName = target.item.medicine.name,
            form = target.item.medicine.doseForm ?: DoseForm.TABLET,
            onConfirm = { amount -> viewModel.addStock(target.item.medicine.id, amount); adding = null },
            onDismiss = { adding = null },
        )
    }
}

@Composable
private fun StockCard(
    row: StockRow,
    today: Long,
    showPerson: Boolean,
    urgent: Boolean,
    onOpen: (Long) -> Unit,
    onAdd: (Long) -> Unit,
) {
    val medicine = row.item.medicine
    val resources = LocalContext.current.resources
    val locale = LocalConfiguration.current.locales[0]
    val colors = MaterialTheme.colorScheme
    val form = medicine.doseForm ?: DoseForm.TABLET
    val stock = medicine.stock
    Card(
        onClick = { onOpen(medicine.id) },
        modifier = Modifier.fillMaxWidth(),
        colors = if (urgent) {
            CardDefaults.cardColors(containerColor = colors.errorContainer, contentColor = colors.onErrorContainer)
        } else {
            CardDefaults.cardColors(containerColor = colors.surfaceContainerLow)
        },
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                listOf(medicine.name, medicine.strength).filter { it.isNotBlank() }.joinToString(" "),
                style = MaterialTheme.typography.titleLarge,
            )
            if (showPerson) {
                Text(
                    row.personName.ifBlank { stringResource(R.string.person_default) },
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            if (medicine.isPaused) {
                Text(stringResource(R.string.paused_label), style = MaterialTheme.typography.bodyLarge)
            }
            if (stock == null) {
                Text(stringResource(R.string.stock_not_tracked_short), style = MaterialTheme.typography.bodyLarge)
            } else {
                Text(
                    if (stock <= 0.0) {
                        stringResource(R.string.stock_out)
                    } else {
                        stringResource(R.string.stock_left, formatAmount(resources, stock, form))
                    },
                    style = MaterialTheme.typography.titleMedium,
                )
                if (row.days != null && stock > 0.0) {
                    Text(daysLeftText(resources, row.days), style = MaterialTheme.typography.bodyMedium)
                }
            }
            val expiry = medicine.expiryDate
            if (expiry != null && isExpiringSoon(expiry, today)) {
                Text(expiryText(resources, expiry, today, locale), style = MaterialTheme.typography.bodyMedium)
            }
            if (urgent) {
                Button(
                    onClick = { onAdd(medicine.id) },
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp).heightIn(min = 56.dp),
                ) { Text(stringResource(R.string.add_stock_button)) }
            } else {
                OutlinedButton(
                    onClick = { onAdd(medicine.id) },
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp).heightIn(min = 56.dp),
                ) { Text(stringResource(R.string.add_stock_button)) }
            }
        }
    }
}
