package com.example.pocketplan.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Paid
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.pocketplan.data.CategoryWithUsage
import com.example.pocketplan.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    vm: BudgetViewModel,
    darkTheme: Boolean,
    onDarkThemeChange: (Boolean) -> Unit,
    onOpenGoals: () -> Unit,
    onMessage: (String, Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val selectedMonthKey by vm.selectedMonthKey.collectAsState()
    val selectedLimit by vm.selectedMonthLimit.collectAsState()
    val transactions by vm.transactions.collectAsState()
    val goals by vm.savingsGoals.collectAsState()
    val expenseReminders by vm.expenseReminders.collectAsState()
    val expenseReminderHour by vm.expenseReminderHour.collectAsState()
    val expenseReminderMinute by vm.expenseReminderMinute.collectAsState()
    val budgetAlerts by vm.budgetAlerts.collectAsState()
    val alertThreshold by vm.budgetAlertThreshold.collectAsState()
    val categories by vm.categories.collectAsState()

    var limitInput by remember(selectedMonthKey, selectedLimit) {
        mutableStateOf(formatAmountInput(selectedLimit))
    }
    var limitError by remember(selectedMonthKey) { mutableStateOf<String?>(null) }
    var limitSuccess by remember(selectedMonthKey) { mutableStateOf<String?>(null) }
    LaunchedEffect(limitSuccess) {
        if (limitSuccess != null) {
            kotlinx.coroutines.delay(4000)
            limitSuccess = null
        }
    }
    val successColor = if (MaterialTheme.colorScheme.background.luminance() > 0.5f) {
        Color(0xFF2E7D32)
    } else {
        Color(0xFF81C784)
    }
    var newCategoryName by remember { mutableStateOf("") }
    var categoryToRename by remember { mutableStateOf<CategoryWithUsage?>(null) }
    var categoryToDelete by remember { mutableStateOf<CategoryWithUsage?>(null) }
    var showClearDataDialog by remember { mutableStateOf(false) }
    val focusManager = LocalFocusManager.current

    val context = LocalContext.current
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) vm.recheckBudgetAlert()
    }

    fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    val selectedSummary = remember(transactions, selectedLimit, selectedMonthKey) {
        vm.monthSummary(transactions, selectedLimit, selectedMonthKey)
    }
    val spent = selectedSummary.spent
    val remaining = selectedSummary.remaining
    val usedPercent = selectedSummary.usedPercent
    val overrun = selectedSummary.overrun

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
    ) {
        Text(
            "Dostosuj PocketPlan do swoich potrzeb.",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(20.dp))

        SettingsCard(
            icon = Icons.Filled.Paid,
            title = "Budżet",
            subtitle = "Ustal miesięczny limit wydatków i kategorie transakcji."
        ) {
            SettingsSubsectionHeader("Limit miesięczny")
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IconButton(onClick = { vm.showPreviousMonth() }) {
                    Icon(
                        Icons.Filled.KeyboardArrowLeft,
                        contentDescription = "Poprzedni miesiąc"
                    )
                }
                Text(
                    monthLabelFromKey(selectedMonthKey),
                    style = MaterialTheme.typography.titleMedium
                )
                IconButton(onClick = { vm.showNextMonth() }) {
                    Icon(
                        Icons.Filled.KeyboardArrowRight,
                        contentDescription = "Następny miesiąc"
                    )
                }
            }
            if (selectedMonthKey != vm.currentMonthDbKey) {
                TextButton(
                    onClick = { vm.selectCurrentMonth() },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Wróć do bieżącego miesiąca")
                }
            }
            Spacer(Modifier.height(8.dp))

            if (selectedLimit > 0) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                "Wydano",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                formatMoney(spent),
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (usedPercent > 90) {
                                    MaterialTheme.colorScheme.error
                                } else {
                                    MaterialTheme.colorScheme.primary
                                }
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        LinearProgressIndicator(
                            progress = { (usedPercent / 100f).toFloat().coerceIn(0f, 1f) },
                            modifier = Modifier.fillMaxWidth(),
                            color = if (usedPercent > 90) {
                                MaterialTheme.colorScheme.error
                            } else {
                                MaterialTheme.colorScheme.primary
                            },
                            trackColor = MaterialTheme.colorScheme.secondaryContainer
                        )
                        Spacer(Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                "Wykorzystano %.0f%%".format(usedPercent),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = if (overrun > 0) {
                                    "Przekroczono o %.2f zł".format(overrun)
                                } else {
                                    "Pozostało: %.2f zł".format(remaining)
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = if (overrun > 0) {
                                    MaterialTheme.colorScheme.error
                                } else {
                                    MaterialTheme.colorScheme.primary
                                }
                            )
                        }
                    }
                }
                Spacer(Modifier.height(14.dp))
            }

            OutlinedTextField(
                value = limitInput,
                onValueChange = {
                    limitInput = filterAmountInput(it)
                    limitError = null
                    limitSuccess = null
                },
                isError = limitError != null,
                supportingText = {
                    val error = limitError
                    val success = limitSuccess
                    if (error != null) {
                        Text(error, color = MaterialTheme.colorScheme.error)
                    } else if (success != null) {
                        Text(success, color = successColor)
                    }
                },
                label = { Text("Limit (zł)") },
                placeholder = { Text("np. 1500") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                trailingIcon = {
                    if (limitInput.isNotEmpty()) {
                        IconButton(onClick = { limitInput = ""; limitSuccess = null }) {
                            Icon(Icons.Filled.Close, "Wyczyść")
                        }
                    }
                }
            )
            Spacer(Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = {
                        val error = vm.validateMonthlyLimit(limitInput)
                        limitError = error
                        limitSuccess = null
                        if (error == null) {
                            val newLimit = vm.saveMonthlyLimit(selectedMonthKey, limitInput)
                            if (newLimit != null) {
                                limitSuccess = "✓ Limit na ${monthLabelFromKey(selectedMonthKey)} zapisany."
                            }
                        }
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Zapisz limit")
                }

                if (selectedLimit > 0) {
                    OutlinedButton(
                        onClick = {
                            vm.setMonthlyLimit(selectedMonthKey, 0.0)
                            limitInput = ""; limitSuccess = null
                            onMessage("✓ Limit na ${monthLabelFromKey(selectedMonthKey)} został usunięty", false)
                        },
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = MaterialTheme.colorScheme.error
                        ),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error)
                    ) {
                        Text("Usuń")
                    }
                }
            }
            SettingsSectionDivider()
            SettingsSubsectionHeader("Kategorie wydatków")
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = newCategoryName,
                    onValueChange = { newCategoryName = it },
                    label = { Text("Nowa kategoria") },
                    modifier = Modifier.weight(1f),
                    singleLine = true
                )
                Button(
                    onClick = {
                        val clean = newCategoryName.trim()
                        when {
                            clean.isEmpty() -> onMessage("Podaj nazwę kategorii", true)
                            categories.any { it.name.equals(clean, ignoreCase = true) } ->
                                onMessage("Kategoria „$clean” już istnieje", true)
                            else -> {
                                vm.addCategory(clean)
                                newCategoryName = ""
                                onMessage("✓ Dodano kategorię „$clean”", false)
                            }
                        }
                    }
                ) {
                    Text("Dodaj")
                }
            }

            if (categories.isEmpty()) {
                Spacer(Modifier.height(12.dp))
                Text(
                    "Brak kategorii. Dodaj pierwszą kategorię powyżej.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                categories.forEachIndexed { index, item ->
                    if (index > 0) {
                        HorizontalDivider(
                            color = MaterialTheme.colorScheme.outlineVariant,
                            modifier = Modifier.padding(vertical = 4.dp)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(item.name, style = MaterialTheme.typography.titleMedium)
                            Text(
                                transactionsCountLabel(item.usageCount),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(onClick = { categoryToRename = item }) {
                            Icon(
                                Icons.Outlined.Edit,
                                contentDescription = "Zmień nazwę kategorii ${item.name}",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(
                            onClick = { categoryToDelete = item },
                            enabled = item.usageCount == 0
                        ) {
                            Icon(
                                Icons.Outlined.Delete,
                                contentDescription = "Usuń kategorię ${item.name}",
                                tint = if (item.usageCount == 0) {
                                    MaterialTheme.colorScheme.error
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.38f)
                                }
                            )
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(16.dp))

        SettingsCard(
            icon = Icons.Filled.Savings,
            title = "Cele oszczędnościowe",
            subtitle = "Zarządzaj celami i odkładaj w zakładce Cele."
        ) {
            if (goals.isEmpty()) {
                Text(
                    "Nie masz jeszcze żadnego celu oszczędnościowego.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                val totalSaved = goals.sumOf { it.saved }
                val totalTarget = goals.sumOf { it.target }
                val totalProgress = if (totalTarget > 0) {
                    (totalSaved / totalTarget * 100.0).toFloat().coerceIn(0f, 100f)
                } else {
                    0f
                }

                Text(
                    "${goalsCountLabel(goals.size)} · odłożono %.2f z %.2f zł"
                        .format(totalSaved, totalTarget),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(8.dp))
                LinearProgressIndicator(
                    progress = { totalProgress / 100f },
                    modifier = Modifier.fillMaxWidth(),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.secondaryContainer
                )
            }
            Spacer(Modifier.height(12.dp))
            OutlinedButton(
                onClick = onOpenGoals,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Przejdź do celów")
            }
        }

        Spacer(Modifier.height(16.dp))

        SettingsCard(
            icon = Icons.Filled.Notifications,
            title = "Powiadomienia",
            subtitle = "Wybierz, kiedy aplikacja ma o nich przypominać."
        ) {
            SettingsSwitchRow(
                title = "Zapisywanie wydatków",
                checked = expenseReminders,
                onCheckedChange = { enabled ->
                    vm.setExpenseReminders(enabled)
                    if (enabled) requestNotificationPermissionIfNeeded()
                }
            )
            if (expenseReminders) {
                Spacer(Modifier.height(12.dp))
                val savedReminderTime = "%02d:%02d".format(expenseReminderHour, expenseReminderMinute)
                var reminderTimeInput by remember(savedReminderTime) { mutableStateOf(savedReminderTime) }
                val parsedReminderTime = parseReminderTime(reminderTimeInput)
                val reminderTimeError = reminderTimeInput.isNotEmpty() && parsedReminderTime == null
                val reminderTimeChanged = parsedReminderTime != null &&
                    (parsedReminderTime.first != expenseReminderHour || parsedReminderTime.second != expenseReminderMinute)

                fun saveReminderTime() {
                    val time = parseReminderTime(reminderTimeInput)
                    if (time == null) {
                        onMessage("Podaj godzinę w formacie GG:MM, np. 20:30", true)
                        return
                    }
                    vm.setExpenseReminderTime(time.first, time.second)
                    reminderTimeInput = "%02d:%02d".format(time.first, time.second)
                    focusManager.clearFocus()
                    onMessage("✓ Przypomnienie ustawione na ${reminderTimeInput}", false)
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = reminderTimeInput,
                        onValueChange = { reminderTimeInput = filterReminderTimeInput(it) },
                        label = { Text("Godzina przypomnienia") },
                        placeholder = { Text("GG:MM") },
                        singleLine = true,
                        isError = reminderTimeError,
                        supportingText = {
                            Text(
                                if (reminderTimeError) "Wpisz godzinę 00:00–23:59" else "Format 24h, np. 20:30"
                            )
                        },
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Number,
                            imeAction = ImeAction.Done
                        ),
                        keyboardActions = KeyboardActions(onDone = { saveReminderTime() }),
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = { saveReminderTime() },
                        enabled = reminderTimeChanged,
                        modifier = Modifier.padding(top = 8.dp)
                    ) {
                        Text("Zapisz")
                    }
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            SettingsSwitchRow(
                title = "Kontrola budżetu",
                checked = budgetAlerts,
                onCheckedChange = { enabled ->
                    vm.setBudgetAlerts(enabled)
                    if (enabled) requestNotificationPermissionIfNeeded()
                }
            )
            if (budgetAlerts) {
                Spacer(Modifier.height(12.dp))
                Text(
                    "Powiadom przy wykorzystaniu",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(8.dp))
                val thresholds = listOf(80, 90, 100)
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    thresholds.forEachIndexed { index, percent ->
                        SegmentedButton(
                            selected = alertThreshold == percent,
                            onClick = { vm.setBudgetAlertThreshold(percent) },
                            shape = SegmentedButtonDefaults.itemShape(
                                index = index,
                                count = thresholds.size
                            )
                        ) {
                            Text("$percent%")
                        }
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            Text(
                "Ustawienia powiadomień są zapisywane lokalnie na urządzeniu.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Spacer(Modifier.height(16.dp))

        SettingsCard(
            icon = Icons.Filled.Tune,
            title = "Preferencje aplikacji",
            subtitle = "Wygląd, dane i informacje o PocketPlan."
        ) {
            SettingsSwitchRow(
                title = "Tryb ciemny",
                checked = darkTheme,
                onCheckedChange = onDarkThemeChange
            )
            SettingsSectionDivider()
            SettingsSubsectionHeader("Dane i prywatność")
            Spacer(Modifier.height(8.dp))
            Text(
                "Transakcje, limity i cele zapisywane są w lokalnej bazie danych aplikacji " +
                    "(Room/SQLite) dostępnej tylko dla PocketPlan. Aplikacja nie wymaga konta, " +
                    "nie łączy się z bankiem i nie wysyła danych do internetu. Dane nie są " +
                    "kopiowane do kopii zapasowej w chmurze. Odinstalowanie aplikacji usuwa wszystkie dane.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(12.dp))
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(16.dp).fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        "Liczba transakcji",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        "${transactions.size}",
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            OutlinedButton(
                onClick = { showClearDataDialog = true },
                enabled = transactions.isNotEmpty(),
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.outlinedButtonColors(
                    contentColor = MaterialTheme.colorScheme.error
                ),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error)
            ) {
                Text("Usuń wszystkie transakcje")
            }
            SettingsSectionDivider()
            SettingsSubsectionHeader("O aplikacji")
            Spacer(Modifier.height(8.dp))
            InfoRow("Wersja", "1.0.0")
            HorizontalDivider(
                color = MaterialTheme.colorScheme.outlineVariant,
                modifier = Modifier.padding(vertical = 8.dp)
            )
            InfoRow("Autor", "Jakub Dobek")
            HorizontalDivider(
                color = MaterialTheme.colorScheme.outlineVariant,
                modifier = Modifier.padding(vertical = 8.dp)
            )
            InfoRow("Numer indeksu", "134904")
            HorizontalDivider(
                color = MaterialTheme.colorScheme.outlineVariant,
                modifier = Modifier.padding(vertical = 8.dp)
            )
            InfoRow("Przedmiot", "PUM")
            HorizontalDivider(
                color = MaterialTheme.colorScheme.outlineVariant,
                modifier = Modifier.padding(vertical = 8.dp)
            )
            InfoRow("Technologia", "Kotlin + Jetpack Compose")
        }

        Spacer(Modifier.height(24.dp))
    }

    if (showClearDataDialog) {
        AlertDialog(
            onDismissRequest = { showClearDataDialog = false },
            icon = {
                Icon(
                    Icons.Outlined.Delete,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error
                )
            },
            title = { Text("Usunąć wszystkie transakcje?") },
            text = {
                Text(
                    "Usuniętych zostanie ${transactionsCountLabel(transactions.size)}. " +
                        "Tej operacji nie można cofnąć. Limity, cele i preferencje pozostaną zachowane."
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        vm.clearAllTransactions()
                        showClearDataDialog = false
                        onMessage("Wszystkie transakcje zostały usunięte", true)
                    },
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = MaterialTheme.colorScheme.error
                    )
                ) {
                    Text("Usuń")
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearDataDialog = false }) {
                    Text("Anuluj")
                }
            }
        )
    }

    categoryToRename?.let { item ->
        var renameInput by remember(item.id) { mutableStateOf(item.name) }
        AlertDialog(
            onDismissRequest = { categoryToRename = null },
            title = { Text("Zmień nazwę kategorii") },
            text = {
                OutlinedTextField(
                    value = renameInput,
                    onValueChange = { renameInput = it },
                    label = { Text("Nazwa") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val clean = renameInput.trim()
                        when {
                            clean.isEmpty() -> onMessage("Podaj nazwę kategorii", true)
                            categories.any { it.id != item.id && it.name.equals(clean, ignoreCase = true) } ->
                                onMessage("Kategoria „$clean” już istnieje", true)
                            else -> {
                                vm.renameCategory(item.id, clean)
                                categoryToRename = null
                                onMessage("✓ Zmieniono nazwę kategorii", false)
                            }
                        }
                    }
                ) {
                    Text("Zapisz")
                }
            },
            dismissButton = {
                TextButton(onClick = { categoryToRename = null }) {
                    Text("Anuluj")
                }
            }
        )
    }

    categoryToDelete?.let { item ->
        AlertDialog(
            onDismissRequest = { categoryToDelete = null },
            icon = {
                Icon(
                    Icons.Outlined.Delete,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error
                )
            },
            title = { Text("Usunąć kategorię?") },
            text = {
                Text("Kategoria „${item.name}” zostanie usunięta. Tej operacji nie można cofnąć.")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        vm.deleteCategory(item.id)
                        categoryToDelete = null
                        onMessage("✓ Usunięto kategorię „${item.name}”", false)
                    },
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = MaterialTheme.colorScheme.error
                    )
                ) {
                    Text("Usuń")
                }
            },
            dismissButton = {
                TextButton(onClick = { categoryToDelete = null }) {
                    Text("Anuluj")
                }
            }
        )
    }
}

@Composable
internal fun SettingsCard(
    icon: ImageVector,
    title: String,
    subtitle: String? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.secondaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column {
                    Text(title, style = MaterialTheme.typography.titleMedium)
                    if (subtitle != null) {
                        Text(
                            subtitle,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
            content()
        }
    }
}

@Composable
internal fun SettingsSwitchRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            title,
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.weight(1f)
        )
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
internal fun SettingsSubsectionHeader(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary
    )
}

@Composable
internal fun SettingsSectionDivider() {
    HorizontalDivider(
        color = MaterialTheme.colorScheme.outlineVariant,
        modifier = Modifier.padding(vertical = 16.dp)
    )
}
