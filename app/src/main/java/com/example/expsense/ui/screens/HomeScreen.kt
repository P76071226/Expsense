package com.example.expsense.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.core.content.ContextCompat
import com.example.expsense.data.Expense
import com.example.expsense.ui.CategoryMap
import com.example.expsense.ui.ExpenseViewModel
import com.example.expsense.ui.TimeFilter
import kotlinx.coroutines.launch
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    viewModel: ExpenseViewModel,
    onNavigateToAdd: () -> Unit,
    onNavigateToEdit: (Int) -> Unit
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val listState = rememberLazyListState()

    val expenses by viewModel.filteredExpenses.collectAsState()
    val searchQuery by viewModel.searchQuery.collectAsState()
    val selectedCategoryFilter by viewModel.selectedCategoryFilter.collectAsState()
    val currentFilter by viewModel.timeFilter.collectAsState()
    val monthlyBudget by viewModel.monthlyBudget.collectAsState()
    val dailyReminderEnabled by viewModel.dailyReminderEnabled.collectAsState()

    var showQuickAddSheet by remember { mutableStateOf(false) }
    var showBudgetDialog by remember { mutableStateOf(false) }
    var isSearchExpanded by remember { mutableStateOf(false) }
    var previewReceiptPath by remember { mutableStateOf<String?>(null) }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (isGranted) {
            viewModel.setDailyReminderEnabled(true)
        }
    }

    val totalIncome = expenses.filter { it.type == "INCOME" }.sumOf { it.amount }
    val totalExpense = expenses.filter { it.type != "INCOME" }.sumOf { it.amount }
    val netBalance = totalIncome - totalExpense

    val categories = listOf("Food", "Transport", "Bills", "Entertainment", "Shopping", "Household", "Health", "Study", "Other")

    val groupedExpenses = remember(expenses) {
        expenses.groupBy { expense ->
            val dateFormat = SimpleDateFormat("MMM dd, yyyy", Locale.getDefault())
            val todayStr = dateFormat.format(Date())
            val dateStr = dateFormat.format(Date(expense.date))
            if (dateStr == todayStr) "Today · $dateStr" else dateStr
        }
    }

    if (showQuickAddSheet) {
        QuickAddExpenseSheet(
            viewModel = viewModel,
            onDismiss = { showQuickAddSheet = false },
            onSaveSuccess = { savedExpense, _ ->
                showQuickAddSheet = false
                coroutineScope.launch {
                    val isInFilter = viewModel.isExpenseInCurrentFilter(savedExpense)
                    val message = if (isInFilter) "Transaction saved" else "Saved. Outside the current filters."
                    if (isInFilter && expenses.isNotEmpty()) {
                        listState.animateScrollToItem(0)
                    }
                    snackbarHostState.showSnackbar(message)
                }
            },
            onSaveError = { errorMsg ->
                coroutineScope.launch {
                    snackbarHostState.showSnackbar(errorMsg)
                }
            }
        )
    }

    if (showBudgetDialog) {
        var budgetText by remember { mutableStateOf(if (monthlyBudget > 0) monthlyBudget.toString() else "") }
        var reminderChecked by remember { mutableStateOf(dailyReminderEnabled) }

        AlertDialog(
            onDismissRequest = { showBudgetDialog = false },
            title = { Text("Settings", fontWeight = FontWeight.Bold) },
            text = {
                Column {
                    Text("Monthly Budget", style = MaterialTheme.typography.titleSmall)
                    Spacer(modifier = Modifier.height(4.dp))
                    OutlinedTextField(
                        value = budgetText,
                        onValueChange = { budgetText = it },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        label = { Text("Budget Amount ($)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(modifier = Modifier.height(20.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Daily Logging Reminder", style = MaterialTheme.typography.titleSmall)
                            Text("Remind me at 8:00 PM daily", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(
                            checked = reminderChecked,
                            onCheckedChange = { checked ->
                                reminderChecked = checked
                                if (checked) {
                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                        val hasPermission = ContextCompat.checkSelfPermission(
                                            context,
                                            Manifest.permission.POST_NOTIFICATIONS
                                        ) == PackageManager.PERMISSION_GRANTED

                                        if (!hasPermission) {
                                            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                        } else {
                                            viewModel.setDailyReminderEnabled(true)
                                        }
                                    } else {
                                        viewModel.setDailyReminderEnabled(true)
                                    }
                                } else {
                                    viewModel.setDailyReminderEnabled(false)
                                }
                            }
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val newBudget = budgetText.toDoubleOrNull() ?: 0.0
                    viewModel.setMonthlyBudget(newBudget)
                    showBudgetDialog = false
                }) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { showBudgetDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    if (previewReceiptPath != null) {
        Dialog(onDismissRequest = { previewReceiptPath = null }) {
            Card(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
                Column(modifier = Modifier.padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    val file = File(previewReceiptPath!!)
                    if (file.exists()) {
                        val bitmap = remember(previewReceiptPath) { BitmapFactory.decodeFile(file.absolutePath) }
                        if (bitmap != null) {
                            Image(
                                bitmap = bitmap.asImageBitmap(),
                                contentDescription = "Receipt Image",
                                modifier = Modifier.fillMaxWidth().height(300.dp),
                                contentScale = ContentScale.Fit
                            )
                        } else {
                            Text("Unable to load receipt image.")
                        }
                    } else {
                        Text("Image file not found.")
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                    Button(onClick = { previewReceiptPath = null }) {
                        Text("Close")
                    }
                }
            }
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    if (isSearchExpanded) {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { viewModel.setSearchQuery(it) },
                            placeholder = { Text("Search transactions...") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                            trailingIcon = {
                                if (searchQuery.isNotEmpty()) {
                                    IconButton(onClick = { viewModel.setSearchQuery("") }) {
                                        Icon(Icons.Default.Clear, contentDescription = "Clear")
                                    }
                                }
                            }
                        )
                    } else {
                        Text("Expsense", fontWeight = FontWeight.Bold)
                    }
                },
                navigationIcon = {
                    if (isSearchExpanded) {
                        IconButton(onClick = {
                            isSearchExpanded = false
                            viewModel.setSearchQuery("")
                        }) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Close Search")
                        }
                    }
                },
                actions = {
                    if (!isSearchExpanded) {
                        IconButton(onClick = { isSearchExpanded = true }) {
                            Icon(Icons.Default.Search, contentDescription = "Search")
                        }
                        IconButton(onClick = { showBudgetDialog = true }) {
                            Icon(Icons.Default.Settings, contentDescription = "Settings")
                        }
                    }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showQuickAddSheet = true },
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer
            ) {
                Icon(Icons.Default.Add, contentDescription = "Add Expense")
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            TabRow(selectedTabIndex = currentFilter.ordinal) {
                Tab(
                    selected = currentFilter == TimeFilter.TODAY,
                    onClick = { viewModel.setTimeFilter(TimeFilter.TODAY) },
                    text = { Text("Today") }
                )
                Tab(
                    selected = currentFilter == TimeFilter.THIS_MONTH,
                    onClick = { viewModel.setTimeFilter(TimeFilter.THIS_MONTH) },
                    text = { Text("This Month") }
                )
                Tab(
                    selected = currentFilter == TimeFilter.ALL_TIME,
                    onClick = { viewModel.setTimeFilter(TimeFilter.ALL_TIME) },
                    text = { Text("All Time") }
                )
            }

            Column(modifier = Modifier.padding(horizontal = 16.dp)) {
                // Summary Card (Income, Expense, Net)
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 12.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            "Net Balance",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            "$${String.format(Locale.getDefault(), "%.2f", netBalance)}",
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (netBalance >= 0) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.error
                        )

                        Spacer(modifier = Modifier.height(12.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceAround
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("Income", style = MaterialTheme.typography.bodySmall)
                                Text(
                                    "+$${String.format(Locale.getDefault(), "%.2f", totalIncome)}",
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF2E7D32)
                                )
                            }
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("Expenses", style = MaterialTheme.typography.bodySmall)
                                Text(
                                    "-$${String.format(Locale.getDefault(), "%.2f", totalExpense)}",
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.error
                                )
                            }
                        }

                        if (currentFilter == TimeFilter.THIS_MONTH && monthlyBudget > 0) {
                            Spacer(modifier = Modifier.height(12.dp))
                            val progress = (totalExpense / monthlyBudget).toFloat().coerceIn(0f, 1f)
                            LinearProgressIndicator(
                                progress = { progress },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .clip(CircleShape),
                                color = if (progress >= 1f) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                "${(progress * 100).toInt()}% of $${monthlyBudget.toInt()} budget used",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                            )
                        }
                    }
                }

                // Category Filter Chips
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChip(
                        selected = selectedCategoryFilter == null,
                        onClick = { viewModel.setSelectedCategoryFilter(null) },
                        label = { Text("All") }
                    )
                    categories.forEach { cat ->
                        FilterChip(
                            selected = selectedCategoryFilter == cat,
                            onClick = { viewModel.setSelectedCategoryFilter(cat) },
                            label = { Text(cat) }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                if (expenses.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                Icons.Default.Receipt,
                                contentDescription = null,
                                modifier = Modifier.size(64.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                "No transactions found",
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                } else {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(bottom = 80.dp)
                    ) {
                        groupedExpenses.forEach { (dateGroup, itemsInGroup) ->
                            val groupIncome = itemsInGroup.filter { it.type == "INCOME" }.sumOf { it.amount }
                            val groupExpense = itemsInGroup.filter { it.type != "INCOME" }.sumOf { it.amount }
                            val groupNet = groupIncome - groupExpense

                            item(key = "header_$dateGroup") {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 8.dp, bottom = 4.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = dateGroup,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        text = "${if (groupNet >= 0) "+" else "-"}$${String.format(Locale.getDefault(), "%.2f", Math.abs(groupNet))}",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            items(itemsInGroup, key = { it.id }) { expense ->
                                Box(modifier = Modifier.animateItem()) {
                                    ExpenseItem(
                                        expense = expense,
                                        onEdit = { onNavigateToEdit(it.id) },
                                        onDelete = { viewModel.deleteExpense(it) },
                                        onReceiptClick = { path -> previewReceiptPath = path }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ExpenseItem(
    expense: Expense,
    onEdit: (Expense) -> Unit,
    onDelete: (Expense) -> Unit,
    onReceiptClick: (String) -> Unit
) {
    val dateFormat = SimpleDateFormat("HH:mm", Locale.getDefault())
    val dateString = dateFormat.format(Date(expense.date))
    val categoryData = CategoryMap.getCategoryData(expense.category)
    val isIncome = expense.type == "INCOME"

    Card(
        modifier = Modifier.fillMaxWidth(),
        onClick = { onEdit(expense) },
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(categoryData.color.copy(alpha = 0.2f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = categoryData.icon,
                    contentDescription = expense.category,
                    tint = categoryData.color,
                    modifier = Modifier.size(24.dp)
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = if (expense.description.isBlank()) expense.category else expense.description,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                    if (expense.isRecurring) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Surface(
                            shape = RoundedCornerShape(4.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer
                        ) {
                            Text(
                                text = expense.frequency,
                                style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
                Text(
                    text = "${expense.category} · $dateString",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (!expense.receiptPath.isNullOrBlank()) {
                IconButton(onClick = { onReceiptClick(expense.receiptPath) }) {
                    Icon(
                        Icons.AutoMirrored.Filled.ReceiptLong,
                        contentDescription = "View Receipt",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }

            Text(
                text = "${if (isIncome) "+" else "-"}$${String.format(Locale.getDefault(), "%.2f", expense.amount)}",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = if (isIncome) Color(0xFF2E7D32) else MaterialTheme.colorScheme.onSurface
            )

            IconButton(onClick = { onDelete(expense) }) {
                Icon(
                    Icons.Default.Delete,
                    contentDescription = "Delete",
                    tint = MaterialTheme.colorScheme.error.copy(alpha = 0.7f)
                )
            }
        }
    }
}
