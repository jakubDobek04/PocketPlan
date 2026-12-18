package com.example.pocketplan

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.pocketplan.data.BudgetLimitEntity
import com.example.pocketplan.data.CategoryEntity
import com.example.pocketplan.data.CategoryWithUsage
import com.example.pocketplan.data.PocketPlanDatabase
import com.example.pocketplan.data.SavingsGoalEntity
import com.example.pocketplan.data.TransactionDao
import com.example.pocketplan.data.TransactionEntity
import com.example.pocketplan.data.toDomain
import com.example.pocketplan.data.toEntity
import com.example.pocketplan.notifications.BudgetAlertChecker
import com.example.pocketplan.notifications.NotificationPrefs
import com.example.pocketplan.notifications.NotificationScheduler
import com.example.pocketplan.ui.MAX_AMOUNT
import com.example.pocketplan.ui.parseAmount
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

data class MonthlyExpense(val label: String, val amount: Double)

data class MonthSummary(
    val spent: Double,
    val income: Double,
    val limit: Double,
    val totalBalance: Double
) {
    val balance: Double get() = income - spent
    val remaining: Double get() = if (limit > 0) (limit - spent).coerceAtLeast(0.0) else 0.0
    val overrun: Double get() = if (limit > 0) (spent - limit).coerceAtLeast(0.0) else 0.0
    val usedPercent: Float get() = if (limit > 0) (spent / limit * 100).toFloat().coerceAtLeast(0f) else 0f
}
data class TransactionValidation(
    val amountError: String? = null,
    val typeError: String? = null
) {
    val isValid: Boolean get() = amountError == null && typeError == null
}

data class SavingsGoalValidation(
    val nameError: String? = null,
    val targetError: String? = null
) {
    val isValid: Boolean get() = nameError == null && targetError == null
    val message: String? get() = nameError ?: targetError
}

class BudgetViewModel(context: Context) : ViewModel() {

    private val appContext: Context = context.applicationContext
    private val sharedPrefs = appContext.getSharedPreferences(NotificationPrefs.PREFS_NAME, Context.MODE_PRIVATE)
    private val gson = Gson()
    private val transactionDao: TransactionDao = PocketPlanDatabase.get(appContext).transactionDao()

    val currentMonthDbKey: String =
        SimpleDateFormat("yyyy-MM", Locale.US).format(Date())

    private val _isReady = MutableStateFlow(false)
    val isReady: StateFlow<Boolean> = _isReady.asStateFlow()
    private var transactionsLoaded = false
    private var monthlyLimitLoaded = false

    private val _transactions = MutableStateFlow<List<Transaction>>(emptyList())
    val transactions: StateFlow<List<Transaction>> = _transactions.asStateFlow()

    private val _categories = MutableStateFlow<List<CategoryWithUsage>>(emptyList())
    val categories: StateFlow<List<CategoryWithUsage>> = _categories.asStateFlow()

    private val _monthlyLimit = MutableStateFlow(0.0)
    val monthlyLimit: StateFlow<Double> = _monthlyLimit.asStateFlow()

    private val _selectedMonthKey = MutableStateFlow(currentMonthDbKey)
    val selectedMonthKey: StateFlow<String> = _selectedMonthKey.asStateFlow()

    private val _selectedMonthLimit = MutableStateFlow(0.0)
    val selectedMonthLimit: StateFlow<Double> = _selectedMonthLimit.asStateFlow()

    private val _savingsGoals = MutableStateFlow<List<SavingsGoal>>(emptyList())
    val savingsGoals: StateFlow<List<SavingsGoal>> = _savingsGoals.asStateFlow()

    private val _expenseReminders = MutableStateFlow(
        sharedPrefs.getBoolean(NotificationPrefs.KEY_EXPENSE_REMINDERS, false)
    )
    val expenseReminders: StateFlow<Boolean> = _expenseReminders.asStateFlow()

    private val _expenseReminderHour = MutableStateFlow(
        sharedPrefs.getInt(NotificationPrefs.KEY_EXPENSE_REMINDER_HOUR, NotificationPrefs.DEFAULT_EXPENSE_REMINDER_HOUR)
    )
    val expenseReminderHour: StateFlow<Int> = _expenseReminderHour.asStateFlow()

    private val _expenseReminderMinute = MutableStateFlow(
        sharedPrefs.getInt(NotificationPrefs.KEY_EXPENSE_REMINDER_MINUTE, NotificationPrefs.DEFAULT_EXPENSE_REMINDER_MINUTE)
    )
    val expenseReminderMinute: StateFlow<Int> = _expenseReminderMinute.asStateFlow()

    private val _budgetAlerts = MutableStateFlow(
        sharedPrefs.getBoolean(NotificationPrefs.KEY_BUDGET_ALERTS, false)
    )
    val budgetAlerts: StateFlow<Boolean> = _budgetAlerts.asStateFlow()

    private val _budgetAlertThreshold = MutableStateFlow(
        sharedPrefs.getInt(NotificationPrefs.KEY_BUDGET_ALERT_THRESHOLD, NotificationPrefs.DEFAULT_BUDGET_ALERT_THRESHOLD)
    )
    val budgetAlertThreshold: StateFlow<Int> = _budgetAlertThreshold.asStateFlow()

    init {
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                importLegacyTransactionsIfNeeded()
                removeSeededDemoDataIfNeeded()
                ensureDefaultCategories()
            }
        }
        viewModelScope.launch {
            transactionDao.getAll().collect { rows ->
                _transactions.value = rows
                    .map { it.toDomain() }
                    .sortedWith(
                        compareByDescending<Transaction> { TransactionDates.sortKey(it.date) }
                            .thenByDescending { it.id }
                    )
                markTransactionsLoaded()
            }
        }
        viewModelScope.launch {
            transactionDao.getCategoriesWithUsage().collect { _categories.value = it }
        }
        viewModelScope.launch {
            transactionDao.getMonthlyLimit(currentMonthDbKey).collect {
                _monthlyLimit.value = it
                markMonthlyLimitLoaded()
            }
        }
        viewModelScope.launch {
            _selectedMonthKey.collectLatest { key ->
                transactionDao.getMonthlyLimit(key).collect { _selectedMonthLimit.value = it }
            }
        }
        viewModelScope.launch {
            transactionDao.getSavingsGoals().collect { rows ->
                _savingsGoals.value = rows.map { it.toDomain() }
            }
        }

        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                NotificationScheduler.syncExpenseReminder(appContext, _expenseReminders.value)
            }
        }

        viewModelScope.launch {
            combine(
                _transactions,
                _monthlyLimit,
                _budgetAlerts,
                _budgetAlertThreshold
            ) { transactions, limit, alertsEnabled, threshold ->
                BudgetAlertChecker.checkAndNotify(
                    context = appContext,
                    transactions = transactions,
                    limit = limit,
                    alertsEnabled = alertsEnabled,
                    thresholdPercent = threshold
                )
            }
                .flowOn(Dispatchers.Default)
                .collect { }
        }
    }

    private fun markTransactionsLoaded() {
        if (transactionsLoaded) return
        transactionsLoaded = true
        updateReady()
    }

    private fun markMonthlyLimitLoaded() {
        if (monthlyLimitLoaded) return
        monthlyLimitLoaded = true
        updateReady()
    }

    private fun updateReady() {
        if (transactionsLoaded && monthlyLimitLoaded) _isReady.value = true
    }

    private suspend fun ensureCategoryId(rawName: String): Int {
        val name = rawName.trim().ifEmpty { "Inne" }
        transactionDao.getCategoryId(name)?.let { return it }
        val inserted = transactionDao.insertCategory(CategoryEntity(name = name))
        if (inserted != -1L) return inserted.toInt()
        return transactionDao.getCategoryId(name) ?: 0
    }
    private suspend fun ensureDefaultCategories() {
        if (sharedPrefs.getBoolean("default_categories_seeded_v1", false)) return

        DEFAULT_CATEGORIES.forEach { ensureCategoryId(it) }

        sharedPrefs.edit().putBoolean("default_categories_seeded_v1", true).commit()
    }

    private suspend fun importLegacyTransactionsIfNeeded() {
        if (sharedPrefs.getBoolean("transactions_migrated_to_room", false)) return

        val json = sharedPrefs.getString("transactions", null)
        if (!json.isNullOrBlank()) {
            try {
                val type = object : TypeToken<List<Transaction>>() {}.type
                val legacy: List<Transaction> = gson.fromJson(json, type) ?: emptyList()
                legacy.forEach { tx ->
                    val categoryId = ensureCategoryId(tx.category)
                    transactionDao.insert(tx.toEntity(categoryId))
                }
            } catch (_: Exception) {

            }
        }

        sharedPrefs.edit()
            .putBoolean("transactions_migrated_to_room", true)
            .commit()
    }


    private suspend fun removeSeededDemoDataIfNeeded() {
        if (sharedPrefs.getBoolean("demo_data_removed_v1", false)) return

        transactionDao.deleteDemoTransactions()

        sharedPrefs.edit().putBoolean("demo_data_removed_v1", true).commit()
    }

    fun validateTransaction(amountInput: String, isExpense: Boolean?): TransactionValidation {
        val amount = parseAmount(amountInput)
        val amountValid = amount != null && amount > 0 && amount <= MAX_AMOUNT
        return TransactionValidation(
            amountError = if (amountValid) null
            else "Podaj kwotę większą od 0",
            typeError = if (isExpense != null) null else "Wybierz, czy to wydatek, czy przychód"
        )
    }

    fun addTransaction(
        amountInput: String,
        category: String,
        description: String,
        isExpense: Boolean?,
        date: String
    ): TransactionValidation {
        val result = validateTransaction(amountInput, isExpense)
        val amount = parseAmount(amountInput)
        if (!result.isValid || amount == null || isExpense == null) return result
        saveNewTransaction(amount, category, description, isExpense, date)
        return result
    }

    private fun saveNewTransaction(amount: Double, category: String, description: String, isExpense: Boolean, date: String) {
        viewModelScope.launch {
            transactionDao.insert(
                TransactionEntity(
                    amount = amount,
                    categoryId = ensureCategoryId(category),
                    description = description.trim(),
                    isExpense = isExpense,
                    date = date
                )
            )
        }
    }

    fun removeTransaction(id: Int) {
        viewModelScope.launch {
            transactionDao.deleteById(id)
        }
    }

    fun updateTransaction(
        id: Int,
        amountInput: String,
        category: String,
        description: String,
        isExpense: Boolean?,
        date: String
    ): TransactionValidation {
        val result = validateTransaction(amountInput, isExpense)
        val amount = parseAmount(amountInput)
        if (!result.isValid || amount == null || isExpense == null) return result
        viewModelScope.launch {
            val categoryId = ensureCategoryId(category)
            transactionDao.updateFields(id, amount, categoryId, description.trim(), isExpense, date)
        }
        return result
    }

    fun validateMonthlyLimit(input: String): String? {
        val value = parseAmount(input)
        return if (value != null && value > 0 && value <= MAX_AMOUNT) null
        else "Podaj poprawną kwotę"
    }

    fun saveMonthlyLimit(monthKey: String, input: String): Double? {
        if (validateMonthlyLimit(input) != null) return null
        val value = parseAmount(input) ?: return null
        setMonthlyLimit(monthKey, value)
        return value
    }

    fun setMonthlyLimit(monthKey: String, limit: Double) {
        val value = if (limit > 0) limit else 0.0
        if (monthKey == currentMonthDbKey) _monthlyLimit.value = value
        if (monthKey == _selectedMonthKey.value) _selectedMonthLimit.value = value
        viewModelScope.launch {
            if (value > 0) {
                transactionDao.upsertBudgetLimit(
                    BudgetLimitEntity(monthKey = monthKey, monthlyLimit = value)
                )
            } else {
                transactionDao.deleteBudgetLimit(monthKey)
            }
        }
    }

    fun showPreviousMonth() = shiftSelectedMonth(-1)

    fun showNextMonth() = shiftSelectedMonth(1)

    fun selectCurrentMonth() {
        if (_selectedMonthKey.value == currentMonthDbKey) return
        _selectedMonthKey.value = currentMonthDbKey
        _selectedMonthLimit.value = 0.0
    }

    private fun shiftSelectedMonth(months: Int) {
        val calendar = Calendar.getInstance().apply {
            time = parseMonthDbKey(_selectedMonthKey.value) ?: Date()
            set(Calendar.DAY_OF_MONTH, 1)
            add(Calendar.MONTH, months)
        }
        _selectedMonthKey.value = SimpleDateFormat("yyyy-MM", Locale.US).format(calendar.time)
        _selectedMonthLimit.value = 0.0
    }

    private fun parseMonthDbKey(key: String): Date? =
        try {
            SimpleDateFormat("yyyy-MM", Locale.US).parse(key)
        } catch (_: Exception) {
            null
        }


    fun validateSavingsGoal(name: String, targetInput: String): SavingsGoalValidation {
        val message = "Podaj nazwę i kwotę celu większą od 0"
        val target = parseAmount(targetInput)
        return SavingsGoalValidation(
            nameError = if (name.isNotBlank()) null else message,
            targetError = if (target != null && target > 0) null else message
        )
    }

    fun addSavingsGoal(name: String, targetInput: String, savedInput: String): SavingsGoalValidation {
        val result = validateSavingsGoal(name, targetInput)
        val target = parseAmount(targetInput)
        if (!result.isValid || target == null) return result
        val saved = parseAmount(savedInput) ?: 0.0
        val clean = name.trim()
        viewModelScope.launch {
            transactionDao.insertSavingsGoal(
                SavingsGoalEntity(
                    name = clean,
                    target = target,
                    saved = saved.coerceAtLeast(0.0)
                )
            )
        }
        return result
    }

    fun updateSavingsGoal(id: Int, name: String, targetInput: String, savedInput: String): SavingsGoalValidation {
        val result = validateSavingsGoal(name, targetInput)
        val target = parseAmount(targetInput)
        if (!result.isValid || target == null) return result
        val saved = parseAmount(savedInput) ?: 0.0
        val clean = name.trim()
        viewModelScope.launch {
            transactionDao.updateSavingsGoal(id, clean, target, saved.coerceAtLeast(0.0))
        }
        return result
    }

    fun deleteSavingsGoal(id: Int) {
        viewModelScope.launch {
            transactionDao.deleteSavingsGoal(id)
        }
    }

    fun depositToSavingsGoal(id: Int, amountInput: String, available: Double? = null): String? {
        val amount = parseAmount(amountInput)
        if (amount == null || amount <= 0 || (available != null && amount > available)) {
            return if (available != null) "Podaj kwotę od 0 do %.2f zł".format(available)
            else "Podaj kwotę większą od 0"
        }
        viewModelScope.launch {
            transactionDao.adjustSavingsGoalSaved(id, amount)
        }
        return null
    }

    fun setExpenseReminders(enabled: Boolean) {
        _expenseReminders.value = enabled
        sharedPrefs.edit().putBoolean(NotificationPrefs.KEY_EXPENSE_REMINDERS, enabled).apply()
        NotificationScheduler.syncExpenseReminder(appContext, enabled)
    }

    fun setExpenseReminderTime(hour: Int, minute: Int) {
        val safeHour = hour.coerceIn(0, 23)
        val safeMinute = minute.coerceIn(0, 59)
        _expenseReminderHour.value = safeHour
        _expenseReminderMinute.value = safeMinute
        sharedPrefs.edit()
            .putInt(NotificationPrefs.KEY_EXPENSE_REMINDER_HOUR, safeHour)
            .putInt(NotificationPrefs.KEY_EXPENSE_REMINDER_MINUTE, safeMinute)
            .apply()
        if (_expenseReminders.value) {
            NotificationScheduler.scheduleExpenseReminder(appContext)
        }
    }

    fun setBudgetAlerts(enabled: Boolean) {
        _budgetAlerts.value = enabled
        sharedPrefs.edit().putBoolean(NotificationPrefs.KEY_BUDGET_ALERTS, enabled).apply()
    }

    fun setBudgetAlertThreshold(threshold: Int) {
        val value = threshold.coerceIn(50, 100)
        _budgetAlertThreshold.value = value
        sharedPrefs.edit().putInt(NotificationPrefs.KEY_BUDGET_ALERT_THRESHOLD, value).apply()
    }

    fun recheckBudgetAlert() {
        BudgetAlertChecker.checkAndNotify(
            context = appContext,
            transactions = _transactions.value,
            limit = _monthlyLimit.value,
            alertsEnabled = _budgetAlerts.value,
            thresholdPercent = _budgetAlertThreshold.value
        )
    }

    fun clearAllTransactions() {
        viewModelScope.launch {
            transactionDao.clearAll()
        }
    }

    fun addCategory(name: String) {
        val clean = name.trim()
        if (clean.isEmpty()) return
        viewModelScope.launch {
            runCatching { transactionDao.insertCategory(CategoryEntity(name = clean)) }
        }
    }

    fun renameCategory(id: Int, name: String) {
        val clean = name.trim()
        if (clean.isEmpty()) return
        viewModelScope.launch {
            runCatching { transactionDao.renameCategory(id, clean) }
        }
    }

    fun deleteCategory(id: Int) {
        viewModelScope.launch {
            transactionDao.deleteCategoryIfUnused(id)
        }
    }

    fun monthSummary(
        transactions: List<Transaction> = _transactions.value,
        limit: Double = _monthlyLimit.value,
        monthKey: String = TransactionDates.currentMonthKey()
    ): MonthSummary {
        var spent = 0.0
        var income = 0.0
        var total = 0.0
        for (tx in transactions) {
            total += if (tx.isExpense) -tx.amount else tx.amount
            if (TransactionDates.monthKey(tx.date) == monthKey) {
                if (tx.isExpense) spent += tx.amount else income += tx.amount
            }
        }
        return MonthSummary(spent = spent, income = income, limit = limit, totalBalance = total)
    }

    fun expensesByCategory(
        transactions: List<Transaction> = _transactions.value,
        monthKey: String = TransactionDates.currentMonthKey()
    ): Map<String, Double> {
        return transactions
            .filter { it.isExpense && TransactionDates.monthKey(it.date) == monthKey }
            .groupBy { it.category }
            .mapValues { entry -> entry.value.sumOf { it.amount } }
            .entries
            .sortedByDescending { it.value }
            .associate { it.key to it.value }
    }

    fun expensesByMonth(
        months: Int = 6,
        transactions: List<Transaction> = _transactions.value
    ): List<MonthlyExpense> {
        val calendar = Calendar.getInstance().apply {
            set(Calendar.DAY_OF_MONTH, 1)
            add(Calendar.MONTH, -(months - 1))
        }
        val keyFormat = SimpleDateFormat("yyyy-MM", Locale.US)
        val labelFormat = SimpleDateFormat("LLL yy", POLISH_LOCALE)

        val totals = transactions
            .filter { it.isExpense }
            .groupBy { TransactionDates.monthKey(it.date) }
            .mapValues { entry -> entry.value.sumOf { it.amount } }

        return (0 until months).map {
            val key = keyFormat.format(calendar.time)
            val label = labelFormat.format(calendar.time).trimEnd('.')
            calendar.add(Calendar.MONTH, 1)
            MonthlyExpense(label = label, amount = totals[key] ?: 0.0)
        }
    }

    companion object {
        private val POLISH_LOCALE: Locale = Locale.Builder().setLanguage("pl").setRegion("PL").build()

        val DEFAULT_CATEGORIES = listOf(
            "Jedzenie",
            "Transport",
            "Rachunki",
            "Rozrywka",
            "Zdrowie",
            "Zakupy",
            "Wypłata",
            "Inne"
        )
    }
}
