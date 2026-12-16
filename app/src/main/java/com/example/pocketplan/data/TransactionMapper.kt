package com.example.pocketplan.data

import com.example.pocketplan.SavingsGoal
import com.example.pocketplan.Transaction

fun Transaction.toEntity(categoryId: Int): TransactionEntity = TransactionEntity(
    id = id,
    amount = amount,
    categoryId = categoryId,
    description = description,
    isExpense = isExpense,
    date = date
)

fun TransactionWithCategory.toDomain(): Transaction = Transaction(
    id = id,
    amount = amount,
    category = categoryName,
    description = description,
    isExpense = isExpense,
    date = date
)

fun SavingsGoalEntity.toDomain(): SavingsGoal = SavingsGoal(
    id = id,
    name = name,
    target = target,
    saved = saved
)
