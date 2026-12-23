package com.yourname.medreminder.ui.history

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
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.yourname.medreminder.R
import com.yourname.medreminder.ui.common.PersonSwitcher
import com.yourname.medreminder.ui.common.ScreenHeader
import com.yourname.medreminder.ui.common.formatDate
import com.yourname.medreminder.ui.common.rememberTimeFormatter

@Composable
fun HistoryScreen(
    onBack: () -> Unit,
    viewModel: HistoryViewModel = viewModel(factory = HistoryViewModel.Factory),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val formatTime = rememberTimeFormatter()
    val colors = MaterialTheme.colorScheme

    Scaffold { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = padding.calculateTopPadding() + 8.dp,
                bottom = padding.calculateBottomPadding() + 24.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item(key = "header") {
                ScreenHeader(title = stringResource(R.string.log_title), subtitle = stringResource(R.string.log_subtitle)) {
                    PersonSwitcher()
                    IconButton(onClick = onBack) {
                        Icon(painterResource(R.drawable.ic_arrow_back), stringResource(R.string.back))
                    }
                }
            }
            if (state.loaded && state.days.isEmpty()) {
                item(key = "empty") {
                    Text(
                        stringResource(R.string.log_empty),
                        style = MaterialTheme.typography.bodyLarge,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth().padding(32.dp),
                    )
                }
            }
            state.days.forEach { day ->
                item(key = "day-${day.date}") {
                    Text(
                        formatDate(day.date),
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.padding(top = 12.dp),
                    )
                }
                items(day.items, key = { "log-${it.id}" }) { log ->
                    val bad = log.status == LogStatus.NOT_GIVEN
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = if (bad) {
                            CardDefaults.cardColors(containerColor = colors.errorContainer, contentColor = colors.onErrorContainer)
                        } else {
                            CardDefaults.cardColors(containerColor = colors.surfaceContainerLow)
                        },
                    ) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                stringResource(R.string.dose_row, formatTime(log.minute), log.dose),
                                style = MaterialTheme.typography.titleMedium,
                            )
                            Text(log.name, style = MaterialTheme.typography.bodyLarge)
                            Text(
                                stringResource(
                                    when (log.status) {
                                        LogStatus.GIVEN -> R.string.log_given
                                        LogStatus.LATE -> R.string.log_late
                                        LogStatus.NOT_GIVEN -> R.string.log_not_given
                                        LogStatus.ASSUMED -> R.string.log_assumed
                                    },
                                ),
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                    }
                }
            }
        }
    }
}
