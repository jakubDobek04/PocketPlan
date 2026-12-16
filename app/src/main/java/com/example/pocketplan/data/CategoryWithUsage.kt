package com.example.pocketplan.data

/** Kategoria wraz z liczbą transakcji, które jej używają. */
data class CategoryWithUsage(
    val id: Int,
    val name: String,
    val usageCount: Int
)
