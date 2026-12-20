package com.example.pocketplan.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.launch
import com.example.pocketplan.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainAppScreen(
    darkTheme: Boolean,
    onDarkThemeChange: (Boolean) -> Unit
) {
    val context = LocalContext.current
    val vm: BudgetViewModel = viewModel { BudgetViewModel(context.applicationContext) }

    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var showAddScreen by rememberSaveable { mutableStateOf(false) }
    var editTransactionId by rememberSaveable { mutableStateOf<Int?>(null) }
    var showAddedBanner by rememberSaveable { mutableStateOf(false) }
    val categories by vm.categories.collectAsState()
    val transactions by vm.transactions.collectAsState()
    val isReady by vm.isReady.collectAsState()
    val transactionToEdit = remember(editTransactionId, transactions) {
        editTransactionId?.let { id -> transactions.firstOrNull { it.id == id } }
    }

    var banner by remember { mutableStateOf<AppBanner?>(null) }
    var bannerCounter by remember { mutableIntStateOf(0) }
    LaunchedEffect(banner) {
        if (banner != null) {
            kotlinx.coroutines.delay(4000)
            banner = null
        }
    }
    val destination = destinations[selectedTab]

    fun showMessage(message: String, isError: Boolean = false) {
        bannerCounter++
        banner = AppBanner(bannerCounter, message, isError)
    }

    var deleteTransactionId by rememberSaveable { mutableStateOf<Int?>(null) }
    val transactionToDelete = remember(deleteTransactionId, transactions) {
        deleteTransactionId?.let { id -> transactions.firstOrNull { it.id == id } }
    }

    fun requestDelete(tx: Transaction) {
        deleteTransactionId = tx.id
    }

    fun openEditor(tx: Transaction?) {
        showAddedBanner = false
        editTransactionId = tx?.id
        showAddScreen = true
    }

    fun closeEditor() {
        showAddScreen = false
        editTransactionId = null
    }

    BackHandler(enabled = showAddScreen) { closeEditor() }
    BackHandler(enabled = !showAddScreen && deleteTransactionId != null) { deleteTransactionId = null }
    BackHandler(enabled = !showAddScreen && selectedTab != 0) { selectedTab = 0 }

    if (showAddScreen) {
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
                    val result = if (currentTx != null) {
                        vm.updateTransaction(currentTx.id, amount, category, description, isExpense, date)
                    } else {
                        vm.addTransaction(amount, category, description, isExpense, date)
                    }
                    if (result.isValid) {
                        closeEditor()
                        selectedTab = 0
                        if (currentTx != null) {
                            showAddedBanner = false
                            showMessage("✓ Zapisano zmiany")
                        } else {
                            showAddedBanner = true
                        }
                    }
                    result
                }
            )
        }
        return
    }

    if (deleteTransactionId != null) {
        val tx = transactionToDelete
        if (tx == null) {
            if (isReady) LaunchedEffect(Unit) { deleteTransactionId = null }
            return
        }
        DeleteTransactionScreen(
            transaction = tx,
            onDismiss = { deleteTransactionId = null },
            onConfirm = {
                vm.removeTransaction(tx.id)
                deleteTransactionId = null
                showAddedBanner = false
                showMessage("✓ Usunięto transakcję")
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
        }
    ) { padding ->
        Box(modifier = Modifier.padding(padding)) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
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
                        onMessage = { message, isError -> showMessage(message, isError) },
                        showAddedBanner = showAddedBanner,
                        onAddedBannerDismiss = { showAddedBanner = false },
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
                    onMessage = { message, isError -> showMessage(message, isError) },
                    showAddedBanner = showAddedBanner,
                    onAddedBannerDismiss = { showAddedBanner = false },
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
        banner?.let { current ->
            BannerMessage(
                text = current.text,
                isError = current.isError,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            )
        }
        }
    }
}

@Composable
internal fun AppScreenContent(
    selectedTab: Int,
    vm: BudgetViewModel,
    darkTheme: Boolean,
    onDarkThemeChange: (Boolean) -> Unit,
    onEditTransaction: (Transaction) -> Unit,
    onDeleteTransaction: (Transaction) -> Unit,
    onOpenGoals: () -> Unit,
    onOpenSettings: () -> Unit,
    onMessage: (String, Boolean) -> Unit,
    showAddedBanner: Boolean = false,
    onAddedBannerDismiss: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    when (selectedTab) {
        0 -> DashboardScreen(
            vm = vm,
            onEditTransaction = onEditTransaction,
            onDeleteTransaction = onDeleteTransaction,
            onOpenSettings = onOpenSettings,
            showAddedBanner = showAddedBanner,
            onAddedBannerDismiss = onAddedBannerDismiss,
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
