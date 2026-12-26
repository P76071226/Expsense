package com.example.expsense.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.expsense.data.CategoryTotal
import com.example.expsense.data.Expense
import com.example.expsense.data.ExpenseRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

enum class TimeFilter {
    TODAY, THIS_MONTH, ALL_TIME
}

data class TrendDataPoint(
    val label: String,
    val amount: Double,
    val fullLabel: String
)

class ExpenseViewModel(private val repository: ExpenseRepository) : ViewModel() {

    private val _timeFilter = MutableStateFlow(TimeFilter.TODAY)
    val timeFilter: StateFlow<TimeFilter> = _timeFilter.asStateFlow()

    fun setTimeFilter(filter: TimeFilter) {
        _timeFilter.value = filter
    }

    private val _selectedMonthOffset = MutableStateFlow(0)
    val selectedMonthOffset: StateFlow<Int> = _selectedMonthOffset.asStateFlow()

    fun previousMonth() {
        _selectedMonthOffset.value -= 1
    }

    fun nextMonth() {
        _selectedMonthOffset.value += 1
    }

    val selectedMonthLabel: StateFlow<String> = _selectedMonthOffset.map { offset ->
        val cal = Calendar.getInstance()
        cal.add(Calendar.MONTH, offset)
        SimpleDateFormat("MMMM yyyy", Locale.getDefault()).format(cal.time)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = SimpleDateFormat("MMMM yyyy", Locale.getDefault()).format(Date())
    )

    private val _statsType = MutableStateFlow("EXPENSE") // "EXPENSE" or "INCOME"
    val statsType: StateFlow<String> = _statsType.asStateFlow()

    fun setStatsType(type: String) {
        _statsType.value = type
    }

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    private val _selectedCategoryFilter = MutableStateFlow<String?>(null)
    val selectedCategoryFilter: StateFlow<String?> = _selectedCategoryFilter.asStateFlow()

    fun setSelectedCategoryFilter(category: String?) {
        _selectedCategoryFilter.value = if (_selectedCategoryFilter.value == category) null else category
    }

    val monthlyBudget: StateFlow<Double> = repository.monthlyBudget

    fun setMonthlyBudget(budget: Double) {
        repository.setMonthlyBudget(budget)
    }

    val dailyReminderEnabled: StateFlow<Boolean> = repository.dailyReminderEnabled

    fun setDailyReminderEnabled(enabled: Boolean) {
        repository.setDailyReminderEnabled(enabled)
    }

    val recentCategories: StateFlow<List<String>> = repository.recentCategories
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val allExpenses: StateFlow<List<Expense>> = repository.allExpenses
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    @OptIn(ExperimentalCoroutinesApi::class)
    private val rawFilteredExpenses: Flow<List<Expense>> = combine(
        _timeFilter,
        _selectedMonthOffset
    ) { filter, monthOffset ->
        filter to monthOffset
    }.flatMapLatest { (filter, monthOffset) ->
        when (filter) {
            TimeFilter.ALL_TIME -> repository.allExpenses
            TimeFilter.TODAY -> {
                val bounds = getTodayBounds()
                repository.getExpensesByDateRange(bounds.first, bounds.second)
            }
            TimeFilter.THIS_MONTH -> {
                val bounds = getSelectedMonthBounds(monthOffset)
                repository.getExpensesByDateRange(bounds.first, bounds.second)
            }
        }
    }

    val filteredExpenses: StateFlow<List<Expense>> = combine(
        rawFilteredExpenses,
        _searchQuery,
        _selectedCategoryFilter
    ) { list, query, category ->
        list.filter { item ->
            val matchesQuery = query.isBlank() ||
                    item.description.contains(query, ignoreCase = true) ||
                    item.category.contains(query, ignoreCase = true)
            val matchesCategory = category == null || item.category.equals(category, ignoreCase = true)
            matchesQuery && matchesCategory
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    @OptIn(ExperimentalCoroutinesApi::class)
    val filteredCategoryTotals: StateFlow<List<CategoryTotal>> = combine(
        rawFilteredExpenses,
        _statsType
    ) { list, type ->
        list.filter {
            if (type == "INCOME") it.type == "INCOME" else it.type != "INCOME"
        }.groupBy { it.category }
            .map { (cat, items) -> CategoryTotal(cat, items.sumOf { it.amount }) }
            .sortedByDescending { it.totalAmount }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    @OptIn(ExperimentalCoroutinesApi::class)
    val trendSpendData: StateFlow<List<TrendDataPoint>> = combine(
        _timeFilter,
        _selectedMonthOffset,
        _statsType
    ) { filter, monthOffset, type ->
        Triple(filter, monthOffset, type)
    }.flatMapLatest { (filter, monthOffset, type) ->
        when (filter) {
            TimeFilter.TODAY -> {
                val bounds = getTodayBounds()
                repository.getExpensesByDateRange(bounds.first, bounds.second).map { list ->
                    val cal = Calendar.getInstance()
                    val hourlyTotals = DoubleArray(24)
                    list.filter { if (type == "INCOME") it.type == "INCOME" else it.type != "INCOME" }
                        .forEach { expense ->
                            cal.timeInMillis = expense.date
                            val hour = cal.get(Calendar.HOUR_OF_DAY)
                            if (hour in 0..23) {
                                hourlyTotals[hour] += expense.amount
                            }
                        }
                    hourlyTotals.mapIndexed { hour, total ->
                        TrendDataPoint(
                            label = String.format(Locale.getDefault(), "%02d", hour),
                            amount = total,
                            fullLabel = String.format(Locale.getDefault(), "%02d:00", hour)
                        )
                    }
                }
            }
            TimeFilter.THIS_MONTH -> {
                val bounds = getSelectedMonthBounds(monthOffset)
                repository.getExpensesByDateRange(bounds.first, bounds.second).map { list ->
                    val cal = Calendar.getInstance()
                    cal.add(Calendar.MONTH, monthOffset)
                    val daysInMonth = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
                    val dayTotals = DoubleArray(daysInMonth)

                    list.filter { if (type == "INCOME") it.type == "INCOME" else it.type != "INCOME" }
                        .forEach { expense ->
                            cal.timeInMillis = expense.date
                            val day = cal.get(Calendar.DAY_OF_MONTH)
                            if (day in 1..daysInMonth) {
                                dayTotals[day - 1] += expense.amount
                            }
                        }
                    dayTotals.mapIndexed { index, total ->
                        val dayNum = index + 1
                        TrendDataPoint(
                            label = "$dayNum",
                            amount = total,
                            fullLabel = "Day $dayNum"
                        )
                    }
                }
            }
            TimeFilter.ALL_TIME -> {
                repository.allExpenses.map { list ->
                    val cal = Calendar.getInstance()
                    val monthTotals = DoubleArray(12)
                    list.filter { if (type == "INCOME") it.type == "INCOME" else it.type != "INCOME" }
                        .forEach { expense ->
                            cal.timeInMillis = expense.date
                            val month = cal.get(Calendar.MONTH)
                            if (month in 0..11) {
                                monthTotals[month] += expense.amount
                            }
                        }
                    val monthNames = arrayOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")
                    monthTotals.mapIndexed { index, total ->
                        TrendDataPoint(
                            label = monthNames[index],
                            amount = total,
                            fullLabel = monthNames[index]
                        )
                    }
                }
            }
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val avgDailySpend: StateFlow<Double> = combine(
        trendSpendData,
        _timeFilter
    ) { list, _ ->
        if (list.isEmpty()) 0.0
        else {
            val nonZeroList = list.filter { it.amount > 0 }
            if (nonZeroList.isEmpty()) 0.0 else list.sumOf { it.amount } / nonZeroList.size
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = 0.0
    )

    val peakSpendPoint: StateFlow<TrendDataPoint?> = trendSpendData.map { list ->
        list.filter { it.amount > 0 }.maxByOrNull { it.amount }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = null
    )

    fun addExpense(expense: Expense) {
        viewModelScope.launch {
            repository.insertExpense(expense)
        }
    }

    suspend fun addExpenseAndGetId(expense: Expense): Long {
        return repository.insertExpense(expense)
    }

    fun isExpenseInCurrentFilter(expense: Expense): Boolean {
        val query = searchQuery.value
        val catFilter = selectedCategoryFilter.value

        val matchesQuery = query.isBlank() ||
                expense.description.contains(query, ignoreCase = true) ||
                expense.category.contains(query, ignoreCase = true)
        val matchesCategory = catFilter == null || expense.category.equals(catFilter, ignoreCase = true)

        if (!matchesQuery || !matchesCategory) return false

        return when (timeFilter.value) {
            TimeFilter.ALL_TIME -> true
            TimeFilter.TODAY -> {
                val bounds = getTodayBounds()
                expense.date in bounds.first..bounds.second
            }
            TimeFilter.THIS_MONTH -> {
                val bounds = getSelectedMonthBounds(selectedMonthOffset.value)
                expense.date in bounds.first..bounds.second
            }
        }
    }

    fun updateExpense(expense: Expense) {
        viewModelScope.launch {
            repository.updateExpense(expense)
        }
    }

    suspend fun getExpenseById(id: Int): Expense? {
        return repository.getExpenseById(id)
    }

    fun deleteExpense(expense: Expense) {
        viewModelScope.launch {
            repository.deleteExpense(expense)
        }
    }

    fun generateCsv(): String {
        val expenses = allExpenses.value
        val header = "Date,Type,Category,Description,Amount,Recurring,Frequency\n"
        val dateFormat = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault())

        val rows = expenses.joinToString(separator = "\n") { expense ->
            val dateStr = dateFormat.format(Date(expense.date))
            val escapedDesc = expense.description.replace("\"", "\"\"")
            val descField = if (escapedDesc.contains(",")) "\"$escapedDesc\"" else escapedDesc
            "$dateStr,${expense.type},${expense.category},$descField,${expense.amount},${expense.isRecurring},${expense.frequency}"
        }

        return header + rows
    }

    private fun getTodayBounds(): Pair<Long, Long> {
        val calendar = Calendar.getInstance()
        calendar.set(Calendar.HOUR_OF_DAY, 0)
        calendar.set(Calendar.MINUTE, 0)
        calendar.set(Calendar.SECOND, 0)
        calendar.set(Calendar.MILLISECOND, 0)
        val start = calendar.timeInMillis

        calendar.set(Calendar.HOUR_OF_DAY, 23)
        calendar.set(Calendar.MINUTE, 59)
        calendar.set(Calendar.SECOND, 59)
        calendar.set(Calendar.MILLISECOND, 999)
        val end = calendar.timeInMillis

        return Pair(start, end)
    }

    private fun getSelectedMonthBounds(monthOffset: Int): Pair<Long, Long> {
        val calendar = Calendar.getInstance()
        calendar.add(Calendar.MONTH, monthOffset)
        calendar.set(Calendar.DAY_OF_MONTH, 1)
        calendar.set(Calendar.HOUR_OF_DAY, 0)
        calendar.set(Calendar.MINUTE, 0)
        calendar.set(Calendar.SECOND, 0)
        calendar.set(Calendar.MILLISECOND, 0)
        val start = calendar.timeInMillis

        calendar.set(Calendar.DAY_OF_MONTH, calendar.getActualMaximum(Calendar.DAY_OF_MONTH))
        calendar.set(Calendar.HOUR_OF_DAY, 23)
        calendar.set(Calendar.MINUTE, 59)
        calendar.set(Calendar.SECOND, 59)
        calendar.set(Calendar.MILLISECOND, 999)
        val end = calendar.timeInMillis

        return Pair(start, end)
    }
}

class ExpenseViewModelFactory(private val repository: ExpenseRepository) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(ExpenseViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return ExpenseViewModel(repository) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}
