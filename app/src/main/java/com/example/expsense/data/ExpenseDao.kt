package com.example.expsense.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface ExpenseDao {
    @Insert
    suspend fun insertExpense(expense: Expense): Long

    @androidx.room.Update
    suspend fun updateExpense(expense: Expense): Int

    @Delete
    suspend fun deleteExpense(expense: Expense): Int

    @Query("SELECT * FROM expenses WHERE id = :id LIMIT 1")
    suspend fun getExpenseById(id: Int): Expense?

    @Query("SELECT * FROM expenses ORDER BY date DESC")
    fun getAllExpenses(): Flow<List<Expense>>

    @Query("SELECT * FROM expenses WHERE date >= :startDate AND date <= :endDate ORDER BY date DESC")
    fun getExpensesByDateRange(startDate: Long, endDate: Long): Flow<List<Expense>>

    @Query("SELECT category, SUM(amount) as totalAmount FROM expenses GROUP BY category")
    fun getExpensesGroupedByCategory(): Flow<List<CategoryTotal>>

    @Query("SELECT category, SUM(amount) as totalAmount FROM expenses WHERE date >= :startDate AND date <= :endDate GROUP BY category")
    fun getExpensesGroupedByCategoryAndDateRange(startDate: Long, endDate: Long): Flow<List<CategoryTotal>>

    @Query("SELECT category FROM expenses GROUP BY category ORDER BY MAX(date) DESC LIMIT 10")
    fun getRecentCategories(): Flow<List<String>>
}

data class CategoryTotal(
    val category: String,
    val totalAmount: Double
)
