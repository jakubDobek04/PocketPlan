package com.example.pocketplan.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.pocketplan.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddTransactionScreen(
    transactionToEdit: Transaction? = null,
    categories: List<String> = emptyList(),
    onDismiss: () -> Unit,
    onSave: (String, String, String, Boolean?, String) -> TransactionValidation
) {
    var amount by rememberSaveable {
        mutableStateOf(transactionToEdit?.amount?.let { formatAmountInput(it) } ?: "")
    }
    var amountError by rememberSaveable { mutableStateOf<String?>(null) }
    var description by rememberSaveable { mutableStateOf(transactionToEdit?.description ?: "") }
    var category by rememberSaveable {
        mutableStateOf(
            transactionToEdit?.category
                ?: categories.firstOrNull { it == "Jedzenie" }
                ?: categories.firstOrNull()
                ?: "Inne"
        )
    }
    var isExpense by rememberSaveable { mutableStateOf<Boolean?>(transactionToEdit?.isExpense) }
    var typeError by rememberSaveable { mutableStateOf<String?>(null) }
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
                                typeError = null
                            },
                            shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2)
                        ) {
                            Text("Wydatek")
                        }
                        SegmentedButton(
                            selected = isExpense == false,
                            onClick = {
                                isExpense = false
                                typeError = null
                            },
                            shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2)
                        ) {
                            Text("Przychód")
                        }
                    }
                    typeError?.let { message ->
                        Spacer(Modifier.height(4.dp))
                        Text(
                            message,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }

                    Spacer(Modifier.height(16.dp))

                    OutlinedTextField(
                        value = amount,
                        onValueChange = {
                            amount = filterAmountInput(it)
                            amountError = null
                        },
                        label = { Text("Kwota (zł)") },
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Decimal,
                            imeAction = ImeAction.Next
                        ),
                        modifier = Modifier.fillMaxWidth(),
                        isError = amountError != null,
                        supportingText = {
                            amountError?.let { message ->
                                Text(
                                    message,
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
                    val result = onSave(amount, category, description.trim(), isExpense, date)
                    amountError = result.amountError
                    typeError = result.typeError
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
