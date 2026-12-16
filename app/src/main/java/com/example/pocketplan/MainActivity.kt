package com.example.pocketplan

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

private data class Destination(
    val title: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

private val destinations = listOf(
    Destination("Pulpit", Icons.Filled.Home, Icons.Outlined.Home),
    Destination("Statystyki", Icons.Filled.Analytics, Icons.Outlined.Analytics),
    Destination("Cele", Icons.Filled.Savings, Icons.Outlined.Savings),
    Destination("Ustawienia", Icons.Filled.Settings, Icons.Outlined.Settings)
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        val savedDarkTheme = ThemePreferences.get(this)
        val systemDarkTheme = (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
            Configuration.UI_MODE_NIGHT_YES
        val initialDarkTheme = savedDarkTheme ?: systemDarkTheme

        // Motyw okna ustawiamy przed utworzeniem widoku, aby tło systemowe widoczne
        // do pierwszej klatki Compose miało ten sam kolor co aplikacja. Bez tego
        // przy wymuszonym motywie widać jasne/ciemne mignięcie przy uruchomieniu.
        if (savedDarkTheme != null) {
            setTheme(
                if (initialDarkTheme) R.style.Theme_PocketPlan_Dark else R.style.Theme_PocketPlan_Light
            )
        }

        // enableEdgeToEdge musi być wywołane przed super.onCreate(), inaczej paski
        // systemowe zmieniają wygląd dopiero po pierwszej klatce (efekt mignięcia).
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(
                lightScrim = android.graphics.Color.TRANSPARENT,
                darkScrim = android.graphics.Color.TRANSPARENT
            ) { initialDarkTheme },
            navigationBarStyle = SystemBarStyle.auto(
                lightScrim = android.graphics.Color.argb(0xe6, 0xFF, 0xFF, 0xFF),
                darkScrim = android.graphics.Color.argb(0x80, 0x1b, 0x1b, 0x1b)
            ) { initialDarkTheme }
        )

        super.onCreate(savedInstanceState)
        NotificationHelper.ensureChannels(this)
        setContent {
            val context = LocalContext.current
            var darkThemeOverride by remember { mutableStateOf(savedDarkTheme) }
            val darkTheme = darkThemeOverride ?: isSystemInDarkTheme()

            PocketPlanTheme(darkTheme = darkTheme) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    MainAppScreen(
                        darkTheme = darkTheme,
                        onDarkThemeChange = { enabled ->
                            darkThemeOverride = enabled
                            ThemePreferences.set(context, enabled)
                        }
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainAppScreen(
    darkTheme: Boolean,
    onDarkThemeChange: (Boolean) -> Unit
) {
    val context = LocalContext.current
    val vm: BudgetViewModel = viewModel { BudgetViewModel(context.applicationContext) }

    // rememberSaveable: wybrana zakładka i otwarty formularz przetrwają obrót ekranu.
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var showAddScreen by rememberSaveable { mutableStateOf(false) }
    var editTransactionId by rememberSaveable { mutableStateOf<Int?>(null) }
    val categories by vm.categories.collectAsState()
    val transactions by vm.transactions.collectAsState()
    val isReady by vm.isReady.collectAsState()
    val transactionToEdit = remember(editTransactionId, transactions) {
        editTransactionId?.let { id -> transactions.firstOrNull { it.id == id } }
    }

    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val destination = destinations[selectedTab]

    fun showMessage(message: String) {
        scope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(message)
        }
    }

    // Id transakcji czekającej na potwierdzenie usunięcia (null = ekran zamknięty).
    // rememberSaveable – ekran potwierdzenia przetrwa obrót ekranu.
    var deleteTransactionId by rememberSaveable { mutableStateOf<Int?>(null) }
    val transactionToDelete = remember(deleteTransactionId, transactions) {
        deleteTransactionId?.let { id -> transactions.firstOrNull { it.id == id } }
    }

    // Każde usuwanie transakcji (ikona kosza, okno szczegółów) najpierw pokazuje ekran potwierdzenia.
    fun requestDelete(tx: Transaction) {
        deleteTransactionId = tx.id
    }

    fun openEditor(tx: Transaction?) {
        editTransactionId = tx?.id
        showAddScreen = true
    }

    fun closeEditor() {
        showAddScreen = false
        editTransactionId = null
    }

    // Systemowy przycisk „Wstecz”: z formularza wraca do aplikacji (zamiast ją zamykać),
    // a z innej zakładki – na Pulpit.
    BackHandler(enabled = showAddScreen) { closeEditor() }
    BackHandler(enabled = !showAddScreen && deleteTransactionId != null) { deleteTransactionId = null }
    BackHandler(enabled = !showAddScreen && selectedTab != 0) { selectedTab = 0 }

    if (showAddScreen) {
        // Edytowana transakcja mogła zostać w międzyczasie usunięta – wtedy zamykamy formularz.
        if (editTransactionId != null && transactionToEdit == null && isReady) {
            LaunchedEffect(Unit) { closeEditor() }
            return
        }
        key(editTransactionId) {
            AddTransactionScreen(
                transactionToEdit = transactionToEdit,
                categories = categories.map { it.name },
                onDismiss = { closeEditor() },
                onSave = { amount, category, description, isExpense, date ->
                    val currentTx = transactionToEdit
                    if (currentTx != null) {
                        vm.updateTransaction(currentTx.id, amount, category, description, isExpense, date)
                    } else {
                        vm.addTransaction(amount, category, description, isExpense, date)
                    }
                    closeEditor()
                    selectedTab = 0
                    showMessage(if (currentTx != null) "Zapisano zmiany" else "Dodano transakcję")
                }
            )
        }
        return
    }

    if (deleteTransactionId != null) {
        val tx = transactionToDelete
        if (tx == null) {
            // Transakcja zniknęła w międzyczasie – zamykamy ekran potwierdzenia.
            if (isReady) LaunchedEffect(Unit) { deleteTransactionId = null }
            return
        }
        DeleteTransactionScreen(
            transaction = tx,
            onDismiss = { deleteTransactionId = null },
            onConfirm = {
                vm.removeTransaction(tx.id)
                deleteTransactionId = null
                showMessage("Usunięto transakcję")
            }
        )
        return
    }

    Scaffold(
        topBar = {
            TopAppBar(title = { Text(destination.title) })
        },
        bottomBar = {
            NavigationBar {
                destinations.forEachIndexed { index, item ->
                    val selected = selectedTab == index
                    NavigationBarItem(
                        selected = selected,
                        onClick = { selectedTab = index },
                        icon = {
                            Icon(
                                imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                contentDescription = null
                            )
                        },
                        label = { Text(item.title) }
                    )
                }
            }
        },
        floatingActionButton = {
            if (selectedTab == 0) {
                ExtendedFloatingActionButton(
                    onClick = { openEditor(null) },
                    icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                    text = { Text("Dodaj transakcję") }
                )
            }
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { padding ->
        BoxWithConstraints(modifier = Modifier.padding(padding)) {
            val useNavigationRail = maxWidth >= 600.dp

            if (useNavigationRail) {
                Row(modifier = Modifier.fillMaxSize()) {
                    NavigationRail(
                        modifier = Modifier.fillMaxHeight(),
                        windowInsets = WindowInsets(0)
                    ) {
                        destinations.forEachIndexed { index, item ->
                            val selected = selectedTab == index
                            NavigationRailItem(
                                selected = selected,
                                onClick = { selectedTab = index },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                        contentDescription = null
                                    )
                                },
                                label = { Text(item.title) }
                            )
                        }
                    }
                    AppScreenContent(
                        selectedTab = selectedTab,
                        vm = vm,
                        darkTheme = darkTheme,
                        onDarkThemeChange = onDarkThemeChange,
                        onEditTransaction = { transaction -> openEditor(transaction) },
                        onDeleteTransaction = { transaction -> requestDelete(transaction) },
                        onOpenGoals = { selectedTab = 2 },
                        onOpenSettings = { selectedTab = 3 },
                        onMessage = { message -> showMessage(message) },
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    )
                }
            } else {
                AppScreenContent(
                    selectedTab = selectedTab,
                    vm = vm,
                    darkTheme = darkTheme,
                    onDarkThemeChange = onDarkThemeChange,
                    onEditTransaction = { transaction -> openEditor(transaction) },
                    onDeleteTransaction = { transaction -> requestDelete(transaction) },
                    onOpenGoals = { selectedTab = 2 },
                        onOpenSettings = { selectedTab = 3 },
                    onMessage = { message -> showMessage(message) },
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
    }
}

@Composable
private fun AppScreenContent(
    selectedTab: Int,
    vm: BudgetViewModel,
    darkTheme: Boolean,
    onDarkThemeChange: (Boolean) -> Unit,
    onEditTransaction: (Transaction) -> Unit,
    onDeleteTransaction: (Transaction) -> Unit,
    onOpenGoals: () -> Unit,
    onOpenSettings: () -> Unit,
    onMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    when (selectedTab) {
        0 -> DashboardScreen(
            vm = vm,
            onEditTransaction = onEditTransaction,
            onDeleteTransaction = onDeleteTransaction,
            onOpenSettings = onOpenSettings,
            modifier = modifier
        )

        1 -> StatisticsScreen(
            vm = vm,
            darkTheme = darkTheme,
            modifier = modifier
        )

        2 -> SavingsGoalsScreen(
            vm = vm,
            onMessage = onMessage,
            modifier = modifier
        )

        else -> SettingsScreen(
            vm = vm,
            darkTheme = darkTheme,
            onDarkThemeChange = onDarkThemeChange,
            onOpenGoals = onOpenGoals,
            onMessage = onMessage,
            modifier = modifier
        )
    }
}

@Composable
fun DashboardScreen(
    vm: BudgetViewModel,
    onEditTransaction: (Transaction) -> Unit,
    onDeleteTransaction: (Transaction) -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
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

    // Podsumowanie liczone raz na zmianę danych, a nie przy każdym odświeżeniu ekranu.
    val summary = remember(transactions, limit) { vm.monthSummary(transactions, limit) }

    // Do czasu wczytania danych nie pokazujemy pustych kart („brak limitu/transakcji”),
    // żeby pulpit nie „przeskakiwał” tuż po uruchomieniu aplikacji.
    // Świadomie bez spinnera – ekran startowy ma być czysty.
    if (!isReady) {
        Box(modifier = modifier.fillMaxSize())
        return
    }

    val spent = summary.spent
    val income = summary.income
    val balance = summary.balance
    val usedPercent = summary.usedPercent
    val overrun = summary.overrun
    // Pasek zmienia kolor na ostrzegawczy od progu ustawionego w powiadomieniach (domyślnie 80%).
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
                // Zwykła kolumna zamiast zagnieżdżonej LazyColumn w przewijanym ekranie:
                // jedno przewijanie całego pulpitu i stopniowe doładowywanie listy.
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

        // Dodatkowy odstęp, żeby pływający przycisk „Dodaj transakcję”
        // nie zasłaniał ostatnich transakcji po przewinięciu do końca.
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

private const val RECENT_TRANSACTIONS_PAGE = 15

@Composable
fun TransactionRow(
    tx: Transaction,
    onDelete: () -> Unit,
    onEdit: () -> Unit,
    onOpenDetails: () -> Unit
) {
    // Kliknięcie w kartę otwiera szczegóły – mniej ikon w wierszu, więcej miejsca na kwotę.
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
private fun TransactionDetailsDialog(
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
private fun DetailRow(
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

@Composable
fun StatisticsScreen(
    vm: BudgetViewModel,
    darkTheme: Boolean,
    modifier: Modifier = Modifier
) {
    val transactions by vm.transactions.collectAsState()
    // Okres analizy wykresu kołowego – domyślnie bieżący miesiąc, można przełączać strzałkami.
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
                        // Wykres skaluje się do szerokości ekranu, ale nie przekracza 200 dp.
                        val chartSize = minOf(maxWidth, 200.dp)

                        Canvas(modifier = Modifier.size(chartSize)) {
                            var startAngle = -90f
                            val strokeWidth = size.minDimension * 0.24f
                            // Grubość obrysu jest rysowana na zewnątrz ścieżki, więc
                            // odsuwamy łuk od krawędzi, aby nie został przycięty.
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
private fun MonthlyBarChart(data: List<MonthlyExpense>, colors: List<Color>) {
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

@Composable
fun SavingsGoalsScreen(
    vm: BudgetViewModel,
    onMessage: (String) -> Unit,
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
                vm.addSavingsGoal(name, target, saved)
                showAddDialog = false
                onMessage("Dodano cel „$name”")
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
                vm.updateSavingsGoal(goal.id, name, target, saved)
                goalToEdit = null
                onMessage("Zapisano cel „$name”")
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
            onConfirm = { amount ->
                vm.depositToSavingsGoal(goal.id, amount)
                goalToDeposit = null
                onMessage("Odłożono ${formatMoney(amount)} na „${goal.name}”")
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
                        onMessage("Usunięto cel „${goal.name}”")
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
private fun SavingsGoalCard(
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
private fun SavingsGoalFormDialog(
    title: String,
    initialName: String,
    initialTarget: String,
    initialSaved: String,
    confirmLabel: String,
    onDismiss: () -> Unit,
    onConfirm: (String, Double, Double) -> Unit
) {
    var name by remember { mutableStateOf(initialName) }
    var target by remember { mutableStateOf(initialTarget) }
    var saved by remember { mutableStateOf(initialSaved) }
    var showError by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = {
                        name = it
                        showError = false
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
                        showError = false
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
                        showError = false
                    },
                    label = { Text("Odłożone (zł)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
                if (showError) {
                    Text(
                        "Podaj nazwę i kwotę celu większą od 0",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val targetValue = parseAmount(target)
                    val savedValue = parseAmount(saved) ?: 0.0
                    if (name.isNotBlank() && targetValue != null && targetValue > 0) {
                        onConfirm(name.trim(), targetValue, savedValue)
                    } else {
                        showError = true
                    }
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
private fun GoalAmountDialog(
    title: String,
    confirmLabel: String,
    available: Double? = null,
    availableLabel: String = "Dostępne",
    onDismiss: () -> Unit,
    onConfirm: (Double) -> Unit
) {
    var amount by remember { mutableStateOf("") }
    var showError by remember { mutableStateOf(false) }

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
                        showError = false
                    },
                    label = { Text("Kwota (zł)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    isError = showError,
                    supportingText = {
                        if (showError) {
                            Text(
                                if (available != null) {
                                    "Podaj kwotę od 0 do %.2f zł".format(available)
                                } else {
                                    "Podaj kwotę większą od 0"
                                },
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
                    val value = parseAmount(amount)
                    if (value != null && value > 0 && (available == null || value <= available)) {
                        onConfirm(value)
                    } else {
                        showError = true
                    }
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

private fun goalsCountLabel(count: Int): String {
    val last = count % 10
    val lastTwo = count % 100
    return when {
        count == 1 -> "1 cel"
        last in 2..4 && lastTwo !in 12..14 -> "$count cele"
        else -> "$count celów"
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    vm: BudgetViewModel,
    darkTheme: Boolean,
    onDarkThemeChange: (Boolean) -> Unit,
    onOpenGoals: () -> Unit,
    onMessage: (String) -> Unit,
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
    var newCategoryName by remember { mutableStateOf("") }
    var categoryToRename by remember { mutableStateOf<CategoryWithUsage?>(null) }
    var categoryToDelete by remember { mutableStateOf<CategoryWithUsage?>(null) }
    var showClearDataDialog by remember { mutableStateOf(false) }
    val focusManager = LocalFocusManager.current

    // Uprawnienie do wyświetlania powiadomień (Android 13+, API 33).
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
                onValueChange = { limitInput = filterAmountInput(it) },
                label = { Text("Limit (zł)") },
                placeholder = { Text("np. 1500") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                trailingIcon = {
                    if (limitInput.isNotEmpty()) {
                        IconButton(onClick = { limitInput = "" }) {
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
                        val newLimit = parseAmount(limitInput)
                        if (newLimit != null && newLimit > 0 && newLimit <= MAX_AMOUNT) {
                            vm.setMonthlyLimit(selectedMonthKey, newLimit)
                            onMessage(
                                "Limit na ${monthLabelFromKey(selectedMonthKey)} zapisany: %.2f zł"
                                    .format(newLimit)
                            )
                        } else {
                            onMessage("Podaj poprawną kwotę (> 0)")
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
                            limitInput = ""
                            onMessage("Limit na ${monthLabelFromKey(selectedMonthKey)} został usunięty")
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
                            clean.isEmpty() -> onMessage("Podaj nazwę kategorii")
                            categories.any { it.name.equals(clean, ignoreCase = true) } ->
                                onMessage("Kategoria „$clean” już istnieje")
                            else -> {
                                vm.addCategory(clean)
                                newCategoryName = ""
                                onMessage("Dodano kategorię „$clean”")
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
                        onMessage("Podaj godzinę w formacie GG:MM, np. 20:30")
                        return
                    }
                    vm.setExpenseReminderTime(time.first, time.second)
                    reminderTimeInput = "%02d:%02d".format(time.first, time.second)
                    focusManager.clearFocus()
                    onMessage("Przypomnienie ustawione na ${reminderTimeInput}")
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
                        onMessage("Usunięto wszystkie transakcje")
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
                            clean.isEmpty() -> onMessage("Podaj nazwę kategorii")
                            categories.any { it.id != item.id && it.name.equals(clean, ignoreCase = true) } ->
                                onMessage("Kategoria „$clean” już istnieje")
                            else -> {
                                vm.renameCategory(item.id, clean)
                                categoryToRename = null
                                onMessage("Zmieniono nazwę kategorii")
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
                        onMessage("Usunięto kategorię „${item.name}”")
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
private fun SettingsCard(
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
private fun SettingsSwitchRow(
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
private fun SettingsSubsectionHeader(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary
    )
}

@Composable
private fun SettingsSectionDivider() {
    HorizontalDivider(
        color = MaterialTheme.colorScheme.outlineVariant,
        modifier = Modifier.padding(vertical = 16.dp)
    )
}

/** Maksymalna kwota pojedynczej transakcji/limitu – chroni przed omyłkowym wpisaniem zbyt wielu cyfr. */
private const val MAX_AMOUNT = 10_000_000.0
private const val MAX_DESCRIPTION_LENGTH = 100

/** Zostawia tylko cyfry i jeden separator dziesiętny, maksymalnie 2 miejsca po przecinku. */
private fun filterAmountInput(input: String): String {
    var separatorUsed = false
    var decimals = 0
    return buildString {
        input.forEach { char ->
            when {
                char in '0'..'9' && !separatorUsed -> if (length < 9) append(char)
                char in '0'..'9' && decimals < 2 -> {
                    append(char)
                    decimals++
                }
                (char == ',' || char == '.') && !separatorUsed -> {
                    append(',')
                    separatorUsed = true
                }
            }
        }
    }
}

/** Parsuje kwotę i zaokrągla ją do pełnych groszy. */
private fun parseAmount(input: String): Double? =
    input.replace(',', '.').toDoubleOrNull()?.let { Math.round(it * 100.0) / 100.0 }

/** Kwota w złotych, np. „1 500,00 zł”. */
private fun formatMoney(value: Double): String = "%,.2f zł".format(polishLocale, value)

/** Kwota ze znakiem, np. „+600,00 zł” lub „−120,50 zł”. */
private fun formatSignedMoney(value: Double): String =
    if (value < 0) "−${formatMoney(-value)}" else "+${formatMoney(value)}"

/** Przesuwa klucz miesiąca `yyyy-MM` o podaną liczbę miesięcy. */
private fun shiftMonthKey(key: String, months: Int): String {
    val format = SimpleDateFormat("yyyy-MM", Locale.US)
    val calendar = Calendar.getInstance().apply {
        time = try {
            format.parse(key)
        } catch (_: Exception) {
            null
        } ?: Date()
        set(Calendar.DAY_OF_MONTH, 1)
        add(Calendar.MONTH, months)
    }
    return format.format(calendar.time)
}

private val polishLocale: Locale = Locale.Builder().setLanguage("pl").setRegion("PL").build()

private fun currentMonthLabel(): String =
    SimpleDateFormat("LLLL yyyy", polishLocale).format(Date())

/** Etykieta miesiąca (np. „grudzień 2026”) na podstawie klucza `yyyy-MM`. */
private fun monthLabelFromKey(key: String): String {
    val date = try {
        SimpleDateFormat("yyyy-MM", Locale.US).parse(key)
    } catch (_: Exception) {
        null
    } ?: Date()
    return SimpleDateFormat("LLLL yyyy", polishLocale).format(date)
}

private fun currentDateString(): String = TransactionDates.today()

/** Parsuje datę `dd.MM.yyyy` jako północ UTC – format wymagany przez Material DatePicker. */
private fun dateStringToUtcMillis(date: String): Long? =
    try {
        SimpleDateFormat(TransactionDates.PATTERN, Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }.parse(date)?.time
    } catch (_: Exception) {
        null
    }

private fun millisToDateString(millis: Long): String =
    SimpleDateFormat(TransactionDates.PATTERN, Locale.US).apply {
        timeZone = TimeZone.getTimeZone("UTC")
    }.format(Date(millis))

private fun transactionsCountLabel(count: Int): String {
    val last = count % 10
    val lastTwo = count % 100
    return when {
        count == 1 -> "1 transakcja"
        last in 2..4 && lastTwo !in 12..14 -> "$count transakcje"
        else -> "$count transakcji"
    }
}

private fun formatAmountInput(value: Double, showZero: Boolean = false): String {
    if (value <= 0.0 && !showZero) return ""
    return if (value % 1.0 == 0.0) {
        value.toLong().toString()
    } else {
        String.format(Locale.US, "%.2f", value).trimEnd('0').replace('.', ',')
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            label,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodyMedium
        )
        Text(value, style = MaterialTheme.typography.bodyMedium)
    }
}

/** Ekran potwierdzenia usunięcia transakcji (bez możliwości cofnięcia). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DeleteTransactionScreen(
    transaction: Transaction,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Usuń transakcję") },
                navigationIcon = {
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Filled.Close, contentDescription = "Zamknij")
                    }
                }
            )
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp)
        ) {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(20.dp)) {
                    Text(
                        "Czy na pewno chcesz usunąć tę transakcję?",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "Po usunięciu transakcja zniknie z historii, a bilans zostanie ponownie " +
                            "obliczony. Tej operacji nie można cofnąć.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(16.dp))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    DeleteSummaryRow("Typ", if (transaction.isExpense) "Wydatek" else "Przychód")
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    DeleteSummaryRow(
                        "Kwota",
                        (if (transaction.isExpense) "−" else "+") + formatMoney(transaction.amount),
                        valueColor = if (transaction.isExpense) {
                            MaterialTheme.colorScheme.error
                        } else {
                            MaterialTheme.colorScheme.primary
                        }
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    DeleteSummaryRow("Data", transaction.date)
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    DeleteSummaryRow("Kategoria", transaction.category)
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    DeleteSummaryRow("Opis", transaction.description.ifBlank { "—" })
                }
            }

            Spacer(Modifier.height(24.dp))
            Button(
                onClick = onConfirm,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError
                )
            ) {
                Icon(Icons.Outlined.Delete, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Usuń")
            }
        }
    }
}

@Composable
private fun DeleteSummaryRow(
    label: String,
    value: String,
    valueColor: Color? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            label,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.width(110.dp)
        )
        Text(
            value,
            style = MaterialTheme.typography.bodyMedium,
            color = valueColor ?: MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f)
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddTransactionScreen(
    transactionToEdit: Transaction? = null,
    categories: List<String> = emptyList(),
    onDismiss: () -> Unit,
    onSave: (Double, String, String, Boolean, String) -> Unit
) {
    // rememberSaveable – wpisane dane nie znikają po obrocie ekranu.
    var amount by rememberSaveable {
        mutableStateOf(transactionToEdit?.amount?.let { formatAmountInput(it) } ?: "")
    }
    var showAmountError by rememberSaveable { mutableStateOf(false) }
    var description by rememberSaveable { mutableStateOf(transactionToEdit?.description ?: "") }
    var category by rememberSaveable {
        mutableStateOf(
            transactionToEdit?.category
                ?: categories.firstOrNull { it == "Jedzenie" }
                ?: categories.firstOrNull()
                ?: "Inne"
        )
    }
    // Brak domyślnego typu przy dodawaniu – użytkownik musi świadomie wybrać wydatek lub przychód.
    // Przy edycji zaznaczony jest obecny typ transakcji.
    var isExpense by rememberSaveable { mutableStateOf<Boolean?>(transactionToEdit?.isExpense) }
    var showTypeError by rememberSaveable { mutableStateOf(false) }
    var date by rememberSaveable { mutableStateOf(transactionToEdit?.date ?: currentDateString()) }
    var showDatePicker by rememberSaveable { mutableStateOf(false) }

    val categoryOptions = remember(categories, category) {
        if (categories.isEmpty()) listOf(category) else categories
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        if (transactionToEdit == null) "Nowa transakcja" else "Edytuj transakcję"
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Filled.Close, contentDescription = "Anuluj")
                    }
                }
            )
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(16.dp)
        ) {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(20.dp)) {
                    Text(
                        "Typ transakcji",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(8.dp))
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        SegmentedButton(
                            selected = isExpense == true,
                            onClick = {
                                isExpense = true
                                showTypeError = false
                            },
                            shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2)
                        ) {
                            Text("Wydatek")
                        }
                        SegmentedButton(
                            selected = isExpense == false,
                            onClick = {
                                isExpense = false
                                showTypeError = false
                            },
                            shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2)
                        ) {
                            Text("Przychód")
                        }
                    }
                    if (showTypeError) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "Wybierz, czy to wydatek, czy przychód",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }

                    Spacer(Modifier.height(16.dp))

                    OutlinedTextField(
                        value = amount,
                        onValueChange = {
                            amount = filterAmountInput(it)
                            showAmountError = false
                        },
                        label = { Text("Kwota (zł)") },
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Decimal,
                            imeAction = ImeAction.Next
                        ),
                        modifier = Modifier.fillMaxWidth(),
                        isError = showAmountError,
                        supportingText = {
                            if (showAmountError) {
                                Text(
                                    "Podaj kwotę większą od 0 (maks. ${formatMoney(MAX_AMOUNT)})",
                                    color = MaterialTheme.colorScheme.error
                                )
                            }
                        },
                        singleLine = true
                    )

                    Spacer(Modifier.height(16.dp))

                    Box(modifier = Modifier.fillMaxWidth()) {
                        OutlinedTextField(
                            value = date,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Data") },
                            trailingIcon = {
                                Icon(
                                    Icons.Outlined.CalendarToday,
                                    contentDescription = "Wybierz datę"
                                )
                            },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true
                        )
                        Box(
                            modifier = Modifier
                                .matchParentSize()
                                .clickable { showDatePicker = true }
                        )
                    }

                    Spacer(Modifier.height(16.dp))

                    var expanded by remember { mutableStateOf(false) }
                    ExposedDropdownMenuBox(
                        expanded = expanded,
                        onExpandedChange = { expanded = !expanded }
                    ) {
                        OutlinedTextField(
                            value = category,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Kategoria") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
                            modifier = Modifier
                                .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable)
                                .fillMaxWidth(),
                            singleLine = true
                        )
                        ExposedDropdownMenu(
                            expanded = expanded,
                            onDismissRequest = { expanded = false }
                        ) {
                            categoryOptions.forEach { item ->
                                DropdownMenuItem(
                                    text = { Text(item) },
                                    onClick = {
                                        category = item
                                        expanded = false
                                    }
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(16.dp))

                    OutlinedTextField(
                        value = description,
                        onValueChange = { if (it.length <= MAX_DESCRIPTION_LENGTH) description = it },
                        label = { Text("Opis (opcjonalnie)") },
                        supportingText = {
                            Text("${description.length}/$MAX_DESCRIPTION_LENGTH")
                        },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                }
            }

            Spacer(Modifier.height(16.dp))

            Button(
                onClick = {
                    val value = parseAmount(amount)
                    val valid = value != null && value > 0 && value <= MAX_AMOUNT
                    showAmountError = !valid
                    val type = isExpense
                    showTypeError = type == null
                    if (valid && value != null && type != null) {
                        onSave(value, category, description.trim(), type, date)
                    }
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(text = if (transactionToEdit == null) "Zapisz transakcję" else "Zapisz zmiany")
            }
        }
    }

    if (showDatePicker) {
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = dateStringToUtcMillis(date)
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { date = millisToDateString(it) }
                        showDatePicker = false
                    }
                ) {
                    Text("OK")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text("Anuluj")
                }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }
}

/** Pozostawia w polu godziny tylko cyfry i separator, maks. 5 znaków (GG:MM). */
internal fun filterReminderTimeInput(raw: String): String =
    raw.map { if (it == '.' || it == ',') ':' else it }
        .filter { it.isDigit() || it == ':' }
        .joinToString("")
        .take(5)

/**
 * Parsuje godzinę wpisaną ręcznie. Akceptuje "GG:MM", "G:MM", "GG.MM" oraz "GGMM".
 * Zwraca parę (godzina, minuta) albo null, gdy format lub zakres jest niepoprawny.
 */
internal fun parseReminderTime(input: String): Pair<Int, Int>? {
    val text = input.trim().replace('.', ':')
    val match = Regex("""^(\d{1,2}):(\d{2})$""").matchEntire(text)
        ?: Regex("""^(\d{2})(\d{2})$""").matchEntire(text)
        ?: return null
    val hour = match.groupValues[1].toInt()
    val minute = match.groupValues[2].toInt()
    if (hour !in 0..23 || minute !in 0..59) return null
    return hour to minute
}
