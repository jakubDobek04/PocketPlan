package com.example.pocketplan.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface TransactionDao {

    @Query(
        """
        SELECT transactions.id AS id,
               transactions.amount AS amount,
               categories.name AS categoryName,
               transactions.description AS description,
               transactions.isExpense AS isExpense,
               transactions.date AS date
        FROM transactions
        INNER JOIN categories ON categories.id = transactions.categoryId
        ORDER BY transactions.id ASC
        """
    )
    fun getAll(): Flow<List<TransactionWithCategory>>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertCategory(category: CategoryEntity): Long

    @Query("SELECT id FROM categories WHERE name = :name COLLATE NOCASE LIMIT 1")
    suspend fun getCategoryId(name: String): Int?

    @Query(
        """
        SELECT c.id AS id,
               c.name AS name,
               COUNT(t.id) AS usageCount
        FROM categories c
        LEFT JOIN transactions t ON t.categoryId = c.id
        GROUP BY c.id, c.name
        ORDER BY c.name COLLATE NOCASE ASC
        """
    )
    fun getCategoriesWithUsage(): Flow<List<CategoryWithUsage>>

    @Query("UPDATE categories SET name = :name WHERE id = :id")
    suspend fun renameCategory(id: Int, name: String)

    @Query(
        """
        DELETE FROM categories
        WHERE id = :id
          AND NOT EXISTS (SELECT 1 FROM transactions WHERE categoryId = :id)
        """
    )
    suspend fun deleteCategoryIfUnused(id: Int)

    @Insert
    suspend fun insert(transaction: TransactionEntity): Long

    @Query(
        """
        UPDATE transactions
        SET amount = :amount,
            categoryId = :categoryId,
            description = :description,
            isExpense = :isExpense,
            date = :date
        WHERE id = :id
        """
    )
    suspend fun updateFields(
        id: Int,
        amount: Double,
        categoryId: Int,
        description: String,
        isExpense: Boolean,
        date: String
    )

    @Query("DELETE FROM transactions WHERE id = :id")
    suspend fun deleteById(id: Int)

    @Query("DELETE FROM transactions WHERE description LIKE '[DEMO]%'")
    suspend fun deleteDemoTransactions()

    @Query("DELETE FROM transactions")
    suspend fun clearAll()

    @Query("SELECT COALESCE((SELECT monthlyLimit FROM budget_limits WHERE monthKey = :monthKey), 0.0)")
    fun getMonthlyLimit(monthKey: String): Flow<Double>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertBudgetLimit(limit: BudgetLimitEntity)

    @Query("DELETE FROM budget_limits WHERE monthKey = :monthKey")
    suspend fun deleteBudgetLimit(monthKey: String)

    @Query("SELECT id, name, target, saved FROM savings_goals ORDER BY id ASC")
    fun getSavingsGoals(): Flow<List<SavingsGoalEntity>>

    @Insert
    suspend fun insertSavingsGoal(goal: SavingsGoalEntity): Long

    @Query("UPDATE savings_goals SET name = :name, target = :target, saved = :saved WHERE id = :id")
    suspend fun updateSavingsGoal(id: Int, name: String, target: Double, saved: Double)

    @Query("UPDATE savings_goals SET saved = MAX(0.0, saved + :delta) WHERE id = :id")
    suspend fun adjustSavingsGoalSaved(id: Int, delta: Double)

    @Query("DELETE FROM savings_goals WHERE id = :id")
    suspend fun deleteSavingsGoal(id: Int)
}
