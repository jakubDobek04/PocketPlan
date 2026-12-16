package com.example.pocketplan

data class Transaction(
    val id: Int,
    val amount: Double,
    val category: String,
    val description: String,
    val isExpense: Boolean,
    val date: String
)