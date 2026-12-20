package com.example.pocketplan.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.pocketplan.*

@Composable
fun SavingsGoalsScreen(
    vm: BudgetViewModel,
    onMessage: (String, Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val goals by vm.savingsGoals.collectAsState()

    var showAddDialog by remember { mutableStateOf(false) }
    var goalToEdit by remember { mutableStateOf<SavingsGoal?>(null) }
    var goalToDelete by remember { mutableStateOf<SavingsGoal?>(null) }
    var goalToDeposit by remember { mutableStateOf<SavingsGoal?>(null) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
    ) {
        Text("Cele oszczędnościowe", style = MaterialTheme.typography.titleLarge)
        Spacer(Modifier.height(4.dp))
        Text(
            "Odkładaj regularnie i obserwuj, jak zbliżasz się do celu.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(16.dp))

        if (goals.isEmpty()) {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        Icons.Filled.Savings,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(48.dp)
                    )
                    Spacer(Modifier.height(12.dp))
                    Text(
                        "Brak celów oszczędnościowych",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "Dodaj pierwszy cel, np. nowy telefon albo wakacje.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(16.dp))
                    Button(onClick = { showAddDialog = true }) {
                        Icon(Icons.Filled.Add, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Dodaj pierwszy cel")
                    }
                }
            }
        } else {
            val totalSaved = goals.sumOf { it.saved }
            val totalTarget = goals.sumOf { it.target }
            val totalProgress = if (totalTarget > 0) {
                (totalSaved / totalTarget * 100.0).toFloat().coerceIn(0f, 100f)
            } else {
                0f
            }

            Card(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    Text(
                        "Łącznie odłożone",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "${formatMoney(totalSaved)} z ${formatMoney(totalTarget)}",
                        style = MaterialTheme.typography.headlineSmall
                    )
                    Spacer(Modifier.height(8.dp))
                    LinearProgressIndicator(
                        progress = { totalProgress / 100f },
                        modifier = Modifier.fillMaxWidth(),
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.secondaryContainer
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "%.0f%% wszystkich celów · ${goalsCountLabel(goals.size)}"
                            .format(totalProgress),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(Modifier.height(16.dp))

            goals.forEach { goal ->
                SavingsGoalCard(
                    goal = goal,
                    onDeposit = { goalToDeposit = goal },
                    onEdit = { goalToEdit = goal },
                    onDelete = { goalToDelete = goal }
                )
                Spacer(Modifier.height(12.dp))
            }

            OutlinedButton(
                onClick = { showAddDialog = true },
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Filled.Add, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Dodaj kolejny cel")
            }
        }

        Spacer(Modifier.height(24.dp))
    }

    if (showAddDialog) {
        SavingsGoalFormDialog(
            title = "Nowy cel oszczędnościowy",
            initialName = "",
            initialTarget = "",
            initialSaved = "",
            confirmLabel = "Dodaj",
            onDismiss = { showAddDialog = false },
            onConfirm = { name, target, saved ->
                val result = vm.addSavingsGoal(name, target, saved)
                if (result.isValid) {
                    showAddDialog = false
                    onMessage("✓ Dodano cel „${name.trim()}”", false)
                }
                result
            }
        )
    }

    goalToEdit?.let { goal ->
        SavingsGoalFormDialog(
            title = "Edytuj cel",
            initialName = goal.name,
            initialTarget = formatAmountInput(goal.target),
            initialSaved = formatAmountInput(goal.saved, showZero = true),
            confirmLabel = "Zapisz",
            onDismiss = { goalToEdit = null },
            onConfirm = { name, target, saved ->
                val result = vm.updateSavingsGoal(goal.id, name, target, saved)
                if (result.isValid) {
                    goalToEdit = null
                    onMessage("✓ Zapisano cel „${name.trim()}”", false)
                }
                result
            }
        )
    }

    goalToDeposit?.let { goal ->
        GoalAmountDialog(
            title = "Odłóż na „${goal.name}”",
            confirmLabel = "Odłóż",
            available = goal.remaining,
            availableLabel = "Pozostało do odłożenia",
            onDismiss = { goalToDeposit = null },
            onConfirm = { amountInput ->
                val error = vm.depositToSavingsGoal(goal.id, amountInput, goal.remaining)
                if (error == null) {
                    goalToDeposit = null
                    onMessage("✓ Odłożono ${formatMoney(parseAmount(amountInput) ?: 0.0)} na „${goal.name}”", false)
                }
                error
            }
        )
    }

    goalToDelete?.let { goal ->
        AlertDialog(
            onDismissRequest = { goalToDelete = null },
            icon = {
                Icon(
                    Icons.Outlined.Delete,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error
                )
            },
            title = { Text("Usunąć cel?") },
            text = {
                Text("Cel „${goal.name}” zostanie usunięty. Tej operacji nie można cofnąć.")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        vm.deleteSavingsGoal(goal.id)
                        goalToDelete = null
                        onMessage("✓ Cel „${goal.name}” został usunięty", false)
                    },
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = MaterialTheme.colorScheme.error
                    )
                ) {
                    Text("Usuń")
                }
            },
            dismissButton = {
                TextButton(onClick = { goalToDelete = null }) {
                    Text("Anuluj")
                }
            }
        )
    }
}

@Composable
internal fun SavingsGoalCard(
    goal: SavingsGoal,
    onDeposit: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(goal.name, style = MaterialTheme.typography.titleMedium)
                    Text(
                        if (goal.isAchieved) {
                            "Kwota w całości odłożona"
                        } else {
                            "Brakuje ${formatMoney(goal.remaining)}"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = if (goal.isAchieved) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                }
                IconButton(onClick = onEdit) {
                    Icon(
                        Icons.Outlined.Edit,
                        contentDescription = "Edytuj cel ${goal.name}",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = onDelete) {
                    Icon(
                        Icons.Outlined.Delete,
                        contentDescription = "Usuń cel ${goal.name}",
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            LinearProgressIndicator(
                progress = { goal.progress / 100f },
                modifier = Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.secondaryContainer
            )
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    "${formatMoney(goal.saved)} / ${formatMoney(goal.target)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    "%.0f%%".format(goal.progress),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            if (!goal.isAchieved) {
                Spacer(Modifier.height(12.dp))
                Button(
                    onClick = onDeposit,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Odłóż")
                }
            }
        }
    }
}

@Composable
internal fun SavingsGoalFormDialog(
    title: String,
    initialName: String,
    initialTarget: String,
    initialSaved: String,
    confirmLabel: String,
    onDismiss: () -> Unit,
    onConfirm: (String, String, String) -> SavingsGoalValidation
) {
    var name by remember { mutableStateOf(initialName) }
    var target by remember { mutableStateOf(initialTarget) }
    var saved by remember { mutableStateOf(initialSaved) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = {
                        name = it
                        errorMessage = null
                    },
                    label = { Text("Nazwa celu") },
                    placeholder = { Text("np. Nowy telefon") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
                OutlinedTextField(
                    value = target,
                    onValueChange = {
                        target = filterAmountInput(it)
                        errorMessage = null
                    },
                    label = { Text("Cel (zł)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
                OutlinedTextField(
                    value = saved,
                    onValueChange = {
                        saved = filterAmountInput(it)
                        errorMessage = null
                    },
                    label = { Text("Odłożone (zł)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
                errorMessage?.let { message ->
                    Text(
                        message,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    errorMessage = onConfirm(name, target, saved).message
                }
            ) {
                Text(confirmLabel)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Anuluj")
            }
        }
    )
}

@Composable
internal fun GoalAmountDialog(
    title: String,
    confirmLabel: String,
    available: Double? = null,
    availableLabel: String = "Dostępne",
    onDismiss: () -> Unit,
    onConfirm: (String) -> String?
) {
    var amount by remember { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (available != null) {
                    Text(
                        "$availableLabel: %.2f zł".format(available),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                OutlinedTextField(
                    value = amount,
                    onValueChange = {
                        amount = filterAmountInput(it)
                        errorMessage = null
                    },
                    label = { Text("Kwota (zł)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    isError = errorMessage != null,
                    supportingText = {
                        errorMessage?.let { message ->
                            Text(
                                message,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    },
                    singleLine = true
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    errorMessage = onConfirm(amount)
                }
            ) {
                Text(confirmLabel)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Anuluj")
            }
        }
    )
}

internal fun goalsCountLabel(count: Int): String {
    val last = count % 10
    val lastTwo = count % 100
    return when {
        count == 1 -> "1 cel"
        last in 2..4 && lastTwo !in 12..14 -> "$count cele"
        else -> "$count celów"
    }
}
