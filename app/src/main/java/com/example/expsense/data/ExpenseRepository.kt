package com.example.expsense.data

import android.content.Context
import androidx.glance.appwidget.updateAll
import com.example.expsense.notifications.NotificationHelper
import com.example.expsense.widget.ExpenseWidget
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

class ExpenseRepository(
    private val expenseDao: ExpenseDao,
    private val context: Context
) {
    private val prefs = context.getSharedPreferences("expsense_prefs", Context.MODE_PRIVATE)

    private val _monthlyBudget = MutableStateFlow(prefs.getFloat("monthly_budget", 0f).toDouble())
    val monthlyBudget: StateFlow<Double> = _monthlyBudget

    private val _dailyReminderEnabled = MutableStateFlow(prefs.getBoolean("daily_reminder", false))
    val dailyReminderEnabled: StateFlow<Boolean> = _dailyReminderEnabled

    private fun updateWidget() {
        CoroutineScope(Dispatchers.IO).launch {
            ExpenseWidget().updateAll(context)
        }
    }

    fun setMonthlyBudget(budget: Double) {
        prefs.edit().putFloat("monthly_budget", budget.toFloat()).apply()
        _monthlyBudget.value = budget
        updateWidget()
    }

    fun setDailyReminderEnabled(enabled: Boolean) {
        prefs.edit().putBoolean("daily_reminder", enabled).apply()
        _dailyReminderEnabled.value = enabled
        if (enabled) {
            NotificationHelper.scheduleDailyReminder(context, 20, 0)
        } else {
            NotificationHelper.cancelDailyReminder(context)
        }
    }

    val allExpenses: Flow<List<Expense>> = expenseDao.getAllExpenses()

    val expensesGroupedByCategory: Flow<List<CategoryTotal>> = expenseDao.getExpensesGroupedByCategory()

    val recentCategories: Flow<List<String>> = expenseDao.getRecentCategories()

    suspend fun insertExpense(expense: Expense): Long {
        val id = expenseDao.insertExpense(expense)
        updateWidget()
        return id
    }

    suspend fun updateExpense(expense: Expense) {
        expenseDao.updateExpense(expense)
        updateWidget()
    }

    suspend fun deleteExpense(expense: Expense) {
        expenseDao.deleteExpense(expense)
        updateWidget()
    }

    suspend fun getExpenseById(id: Int): Expense? {
        return expenseDao.getExpenseById(id)
    }

    fun getExpensesByDateRange(startDate: Long, endDate: Long): Flow<List<Expense>> {
        return expenseDao.getExpensesByDateRange(startDate, endDate)
    }

    fun getExpensesGroupedByCategoryAndDateRange(startDate: Long, endDate: Long): Flow<List<CategoryTotal>> {
        return expenseDao.getExpensesGroupedByCategoryAndDateRange(startDate, endDate)
    }
}
