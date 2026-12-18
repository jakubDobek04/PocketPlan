package com.example.pocketplan.ui

import android.Manifest
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Paid
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.outlined.Analytics
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Savings
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.pocketplan.data.CategoryWithUsage
import com.example.pocketplan.notifications.NotificationHelper
import com.example.pocketplan.ui.theme.PocketPlanTheme
import com.example.pocketplan.ui.theme.chartColors
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import com.example.pocketplan.*
import com.example.pocketplan.data.*

@Composable
fun DashboardScreen(
    vm: BudgetViewModel,
    onEditTransaction: (Transaction) -> Unit,
    onDeleteTransaction: (Transaction) -> Unit,
    onOpenSettings: () -> Unit,
    showAddedBanner: Boolean = false,
    onAddedBannerDismiss: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    LaunchedEffect(showAddedBanner) {
        if (showAddedBanner) {
            kotlinx.coroutines.delay(4000)
            onAddedBannerDismiss()
        }
    }
    val transactions by vm.transactions.collectAsState()
    val limit by vm.monthlyLimit.collectAsState()
    val isReady by vm.isReady.collectAsState()
    val alertThreshold by vm.budgetAlertThreshold.collectAsState()
    var selectedTransaction by remember { mutableStateOf<Transaction?>(null) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var visibleCount by rememberSaveable { mutableIntStateOf(RECENT_TRANSACTIONS_PAGE) }

    val filteredTransactions = remember(transactions, searchQuery) {
        val query = searchQuery.trim()
        if (query.isBlank()) {
            transactions
        } else {
            val normalizedQuery = query.replace(',', '.')
            transactions.filter { tx ->
                val text = listOf(
                    tx.category,
                    tx.description,
                    tx.date,
                    "%.2f".format(tx.amount),
                    tx.amount.toString(),
                    if (tx.isExpense) "wydatek" else "przychód"
                ).joinToString(" ")
                text.contains(query, ignoreCase = true) ||
                    text.replace(',', '.').contains(normalizedQuery, ignoreCase = true)
            }
        }
    }

    val summary = remember(transactions, limit) { vm.monthSummary(transactions, limit) }

    if (!isReady) {
        Box(modifier = modifier.fillMaxSize())
        return
    }

    val spent = summary.spent
    val income = summary.income
    val balance = summary.balance
    val usedPercent = summary.usedPercent
    val overrun = summary.overrun
    val usageColor = if (usedPercent >= alertThreshold) {
        MaterialTheme.colorScheme.error
    } else {
        MaterialTheme.colorScheme.primary
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
    ) {
        if (showAddedBanner) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color(0xFFE8F5E9))
                    .border(1.dp, Color(0xFF4CAF50), RoundedCornerShape(8.dp))
                    .padding(horizontal = 12.dp, vertical = 10.dp)
            ) {
                Text(
                    text = "✓ Dodano transakcję – bilans zaktualizowany.",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF1B5E20)
                )
            }
            Spacer(Modifier.height(12.dp))
        }
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(20.dp)) {
                Text(
                    text = "Limit wydatków na ${currentMonthLabel()}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (limit <= 0.0) {
                    Text(
                        text = "Nie ustawiono limitu na ten miesiąc.",
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.padding(top = 8.dp)
                    )
                    Text(
                        "Wydano w tym miesiącu: ${formatMoney(spent)}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(onClick = onOpenSettings) {
                        Text("Ustaw limit")
                    }
                } else {
                    Text(
                        text = formatMoney(limit),
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(Modifier.height(16.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            "Wydano: ${formatMoney(spent)}",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Text(
                            text = if (overrun > 0) {
                                "Przekroczono o ${formatMoney(overrun)}"
                            } else {
                                "Pozostało: ${formatMoney(summary.remaining)}"
                            },
                            color = if (overrun > 0) {
                                MaterialTheme.colorScheme.error
                            } else {
                                MaterialTheme.colorScheme.primary
                            },
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                    Spacer(Modifier.height(8.dp))

                    LinearProgressIndicator(
                        progress = { (usedPercent / 100f).coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth(),
                        color = usageColor,
                        trackColor = MaterialTheme.colorScheme.secondaryContainer
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "Wykorzystano %.0f%% limitu".format(usedPercent),
                        style = MaterialTheme.typography.bodySmall,
                        color = if (usedPercent >= alertThreshold) {
                            usageColor
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(20.dp)) {
                Text(
                    text = "Bilans miesiąca · ${currentMonthLabel()}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        "Przychody",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        "+${formatMoney(income)}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        "Wydatki",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        "−${formatMoney(spent)}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error
                    )
                }

                Spacer(Modifier.height(12.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Spacer(Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Bilans", style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = formatSignedMoney(balance),
                        style = MaterialTheme.typography.headlineSmall,
                        color = if (balance < 0) {
                            MaterialTheme.colorScheme.error
                        } else {
                            MaterialTheme.colorScheme.primary
                        }
                    )
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = if (balance < 0) {
                        "Wydatki przekraczają przychody o ${formatMoney(-balance)}."
                    } else {
                        "Tyle zostaje z wpływów po opłaceniu wydatków."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = if (balance < 0) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        "Saldo wszystkich transakcji",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        formatSignedMoney(summary.totalBalance),
                        style = MaterialTheme.typography.bodySmall,
                        color = if (summary.totalBalance < 0) {
                            MaterialTheme.colorScheme.error
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        }
                    )
                }
            }
        }

        Spacer(Modifier.height(24.dp))

        Text("Lista ostatnich transakcji", style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(12.dp))

        if (transactions.isNotEmpty()) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = {
                    searchQuery = it
                    visibleCount = RECENT_TRANSACTIONS_PAGE
                },
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text("Szukaj") },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Filled.Close, contentDescription = "Wyczyść wyszukiwanie")
                        }
                    }
                },
                singleLine = true
            )
            Spacer(Modifier.height(12.dp))
        }

        when {
            transactions.isEmpty() -> {
                Text(
                    "Brak transakcji. Dodaj pierwszy wydatek lub przychód.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            filteredTransactions.isEmpty() -> {
                Text(
                    "Brak wyników dla: \"${searchQuery.trim()}\"",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            else -> {
                if (searchQuery.isNotBlank()) {
                    Text(
                        "Znaleziono: ${filteredTransactions.size}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(8.dp))
                }
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    filteredTransactions.take(visibleCount).forEach { tx ->
                        key(tx.id) {
                            TransactionRow(
                                tx = tx,
                                onDelete = { onDeleteTransaction(tx) },
                                onEdit = { onEditTransaction(tx) },
                                onOpenDetails = { selectedTransaction = tx }
                            )
                        }
                    }
                }
                val hidden = filteredTransactions.size - visibleCount
                if (hidden > 0) {
                    Spacer(Modifier.height(8.dp))
                    TextButton(
                        onClick = { visibleCount += RECENT_TRANSACTIONS_PAGE },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Pokaż więcej (${transactionsCountLabel(hidden)} ukrytych)")
                    }
                }
            }
        }

        Spacer(Modifier.height(88.dp))
    }

    selectedTransaction?.let { tx ->
        TransactionDetailsDialog(
            transaction = tx,
            onDismiss = { selectedTransaction = null },
            onEdit = {
                selectedTransaction = null
                onEditTransaction(tx)
            },
            onDelete = {
                selectedTransaction = null
                onDeleteTransaction(tx)
            }
        )
    }
}

internal const val RECENT_TRANSACTIONS_PAGE = 15

@Composable
fun TransactionRow(
    tx: Transaction,
    onDelete: () -> Unit,
    onEdit: () -> Unit,
    onOpenDetails: () -> Unit
) {
    Card(onClick = onOpenDetails, modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.padding(start = 16.dp, top = 12.dp, bottom = 12.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(tx.category, style = MaterialTheme.typography.titleMedium)
                if (tx.description.isNotEmpty()) {
                    Text(
                        tx.description,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    tx.date,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(Modifier.width(8.dp))
            Text(
                text = (if (tx.isExpense) "−" else "+") + formatMoney(tx.amount),
                color = if (tx.isExpense) {
                    MaterialTheme.colorScheme.error
                } else {
                    MaterialTheme.colorScheme.primary
                },
                style = MaterialTheme.typography.titleMedium,
                textAlign = TextAlign.End
            )

            IconButton(onClick = onEdit) {
                Icon(
                    Icons.Outlined.Edit,
                    contentDescription = "Edytuj",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(onClick = onDelete) {
                Icon(
                    Icons.Outlined.Delete,
                    contentDescription = "Usuń",
                    tint = MaterialTheme.colorScheme.error
                )
            }
        }
    }
}

@Composable
internal fun TransactionDetailsDialog(
    transaction: Transaction,
    onDismiss: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Szczegóły transakcji") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                DetailRow(
                    label = "Kwota",
                    value = (if (transaction.isExpense) "−" else "+") +
                        formatMoney(transaction.amount),
                    valueColor = if (transaction.isExpense) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.primary
                    }
                )
                DetailRow("Typ", if (transaction.isExpense) "Wydatek" else "Przychód")
                DetailRow("Kategoria", transaction.category)
                DetailRow("Opis", transaction.description.ifBlank { "—" })
                DetailRow("Data", transaction.date)
            }
        },
        confirmButton = {
            TextButton(onClick = onEdit) { Text("Edytuj") }
        },
        dismissButton = {
            Row {
                TextButton(
                    onClick = onDelete,
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = MaterialTheme.colorScheme.error
                    )
                ) { Text("Usuń") }
                TextButton(onClick = onDismiss) { Text("Zamknij") }
            }
        }
    )
}

@Composable
internal fun DetailRow(
    label: String,
    value: String,
    valueColor: Color? = null
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyLarge,
            color = valueColor ?: MaterialTheme.colorScheme.onSurface
        )
    }
}
