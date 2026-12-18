package com.example.pocketplan.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.KeyboardArrowRight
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.pocketplan.ui.theme.chartColors
import com.example.pocketplan.*

@Composable
fun StatisticsScreen(
    vm: BudgetViewModel,
    darkTheme: Boolean,
    modifier: Modifier = Modifier
) {
    val transactions by vm.transactions.collectAsState()
    var statsMonthKey by rememberSaveable { mutableStateOf(TransactionDates.currentMonthKey()) }
    val data = remember(transactions, statsMonthKey) {
        vm.expensesByCategory(transactions, statsMonthKey)
    }
    val monthlyData = remember(transactions) { vm.expensesByMonth(transactions = transactions) }
    val incomeInMonth = remember(transactions, statsMonthKey) {
        transactions
            .filter { !it.isExpense && TransactionDates.monthKey(it.date) == statsMonthKey }
            .sumOf { it.amount }
    }
    val colors = chartColors(darkTheme)

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
    ) {
        Text("Wydatki według kategorii", style = MaterialTheme.typography.titleLarge)
        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            IconButton(onClick = { statsMonthKey = shiftMonthKey(statsMonthKey, -1) }) {
                Icon(Icons.Filled.KeyboardArrowLeft, contentDescription = "Poprzedni miesiąc")
            }
            Text(monthLabelFromKey(statsMonthKey), style = MaterialTheme.typography.titleMedium)
            IconButton(onClick = { statsMonthKey = shiftMonthKey(statsMonthKey, 1) }) {
                Icon(Icons.Filled.KeyboardArrowRight, contentDescription = "Następny miesiąc")
            }
        }
        if (statsMonthKey != TransactionDates.currentMonthKey()) {
            TextButton(
                onClick = { statsMonthKey = TransactionDates.currentMonthKey() },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Wróć do bieżącego miesiąca")
            }
        }
        Spacer(Modifier.height(8.dp))

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp)) {
                if (data.isEmpty()) {
                    Text(
                        "Brak wydatków w miesiącu: ${monthLabelFromKey(statsMonthKey)}.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    val total = data.values.sum()

                    BoxWithConstraints(
                        modifier = Modifier.fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) {
                        val chartSize = minOf(maxWidth, 200.dp)

                        Canvas(modifier = Modifier.size(chartSize)) {
                            var startAngle = -90f
                            val strokeWidth = size.minDimension * 0.24f
                            val inset = strokeWidth / 2f + 1f
                            val arcTopLeft = Offset(inset, inset)
                            val arcSize = Size(
                                width = size.width - inset * 2f,
                                height = size.height - inset * 2f
                            )
                            val gap = if (data.size > 1) 1f else 0f

                            data.values.forEachIndexed { index, value ->
                                val sweepAngle = (value.toFloat() / total.toFloat()) * 360f
                                drawArc(
                                    color = colors[index % colors.size],
                                    startAngle = startAngle,
                                    sweepAngle = (sweepAngle - gap).coerceAtLeast(0f),
                                    useCenter = false,
                                    topLeft = arcTopLeft,
                                    size = arcSize,
                                    style = Stroke(width = strokeWidth)
                                )
                                startAngle += sweepAngle
                            }
                        }
                    }

                    Spacer(Modifier.height(16.dp))
                    data.entries.forEachIndexed { index, entry ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(12.dp)
                                    .clip(MaterialTheme.shapes.extraSmall)
                                    .background(colors[index % colors.size])
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                "${entry.key}: ${formatMoney(entry.value)}",
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                "%.0f%%".format(entry.value / total * 100),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(Modifier.height(4.dp))
                    }

                    HorizontalDivider(
                        color = MaterialTheme.colorScheme.outlineVariant,
                        modifier = Modifier.padding(vertical = 12.dp)
                    )
                    Text(
                        "Suma wydatków: ${formatMoney(total)}",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    val topCategory = data.entries.first()
                    Text(
                        "Najwięcej wydajesz na: ${topCategory.key} " +
                            "(%.0f%%)".format(topCategory.value / total * 100),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (incomeInMonth > 0) {
                        Text(
                            "Przychody w tym okresie: ${formatMoney(incomeInMonth)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(24.dp))

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    "Wydatki w ostatnich 6 miesiącach",
                    style = MaterialTheme.typography.titleMedium
                )
                Spacer(Modifier.height(16.dp))
                MonthlyBarChart(data = monthlyData, colors = colors)
                val monthsWithExpenses = monthlyData.filter { it.amount > 0 }
                if (monthsWithExpenses.isNotEmpty()) {
                    Spacer(Modifier.height(12.dp))
                    Text(
                        "Średnio miesięcznie: ${formatMoney(monthlyData.sumOf { it.amount } / monthlyData.size)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (monthlyData.size >= 2) {
                        val current = monthlyData.last().amount
                        val previous = monthlyData[monthlyData.size - 2].amount
                        val diff = current - previous
                        Text(
                            when {
                                previous <= 0.0 -> "W poprzednim miesiącu nie było wydatków."
                                diff > 0 -> "Ten miesiąc: o ${formatMoney(diff)} więcej niż poprzedni."
                                diff < 0 -> "Ten miesiąc: o ${formatMoney(-diff)} mniej niż poprzedni."
                                else -> "Ten miesiąc: tyle samo co poprzedni."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
internal fun MonthlyBarChart(data: List<MonthlyExpense>, colors: List<Color>) {
    val maxAmount = data.maxOfOrNull { it.amount } ?: 0.0
    val trackColor = MaterialTheme.colorScheme.surfaceContainerHigh

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(modifier = Modifier.fillMaxWidth()) {
            data.forEach { month ->
                Text(
                    text = if (month.amount > 0) "%.0f".format(month.amount) else "",
                    modifier = Modifier.weight(1f),
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Spacer(Modifier.height(4.dp))
        Canvas(modifier = Modifier.fillMaxWidth().height(150.dp)) {
            val barCount = data.size.coerceAtLeast(1)
            val slotWidth = size.width / barCount
            val barWidth = slotWidth * 0.55f
            val cornerRadius = CornerRadius(minOf(8f, barWidth / 2f))

            data.forEachIndexed { index, month ->
                val left = index * slotWidth + (slotWidth - barWidth) / 2f

                drawRoundRect(
                    color = trackColor,
                    topLeft = Offset(left, 0f),
                    size = Size(barWidth, size.height),
                    cornerRadius = cornerRadius
                )

                val barHeight = if (maxAmount <= 0.0) {
                    0f
                } else {
                    (month.amount / maxAmount).toFloat() * size.height
                }

                if (barHeight > 0f) {
                    drawRoundRect(
                        color = colors[index % colors.size],
                        topLeft = Offset(left, size.height - barHeight),
                        size = Size(barWidth, barHeight),
                        cornerRadius = cornerRadius
                    )
                }
            }
        }

        Spacer(Modifier.height(4.dp))
        Row(modifier = Modifier.fillMaxWidth()) {
            data.forEach { month ->
                Text(
                    text = month.label,
                    modifier = Modifier.weight(1f),
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
