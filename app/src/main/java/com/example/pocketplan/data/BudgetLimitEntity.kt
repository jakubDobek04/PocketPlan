package com.example.pocketplan.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "budget_limits")
data class BudgetLimitEntity(
    @PrimaryKey val monthKey: String,
    val monthlyLimit: Double
)
