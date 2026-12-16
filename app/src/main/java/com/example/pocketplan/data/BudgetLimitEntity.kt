package com.example.pocketplan.data

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Miesięczny limit budżetu. Klucz w formacie `yyyy-MM`, np. `2026-11`,
 * dzięki czemu każdy miesiąc ma własny, niezależny limit.
 */
@Entity(tableName = "budget_limits")
data class BudgetLimitEntity(
    @PrimaryKey val monthKey: String,
    val monthlyLimit: Double
)
