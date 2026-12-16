package com.example.pocketplan.data

data class TransactionWithCategory(
    val id: Int,
    val amount: Double,
    val categoryName: String,
    val description: String,
    val isExpense: Boolean,
    val date: String
)
