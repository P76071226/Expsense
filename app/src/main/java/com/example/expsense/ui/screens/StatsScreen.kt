package com.example.expsense.ui.screens

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ShowChart
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.example.expsense.ui.CategoryMap
import com.example.expsense.ui.ExpenseViewModel
import com.example.expsense.ui.TimeFilter
import java.io.File
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StatsScreen(viewModel: ExpenseViewModel) {
    val categoryTotals by viewModel.filteredCategoryTotals.collectAsState()
    val currentFilter by viewModel.timeFilter.collectAsState()
    val selectedMonthLabel by viewModel.selectedMonthLabel.collectAsState()
    val statsType by viewModel.statsType.collectAsState()
    val trendSpendData by viewModel.trendSpendData.collectAsState()
    val avgDailySpend by viewModel.avgDailySpend.collectAsState()
    val peakSpendPoint by viewModel.peakSpendPoint.collectAsState()
    val filteredExpenses by viewModel.filteredExpenses.collectAsState()
    val context = LocalContext.current

    var selectedCategoryForDetails by remember { mutableStateOf<String?>(null) }

    val primaryBarColor = MaterialTheme.colorScheme.primary
    val accentPeakColor = MaterialTheme.colorScheme.tertiary
    val baselineColor = MaterialTheme.colorScheme.outlineVariant

    if (selectedCategoryForDetails != null) {
        val categoryName = selectedCategoryForDetails!!
        val categoryExpenses = filteredExpenses.filter {
            it.category == categoryName && (if (statsType == "INCOME") it.type == "INCOME" else it.type != "INCOME")
        }

        ModalBottomSheet(onDismissRequest = { selectedCategoryForDetails = null }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
            ) {
                Text(
                    text = "$categoryName Transactions (${categoryExpenses.size})",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(12.dp))

                if (categoryExpenses.isEmpty()) {
                    Text("No transactions found.", style = MaterialTheme.typography.bodyMedium)
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.heightIn(max = 350.dp)
                    ) {
                        items(categoryExpenses) { expense ->
                            ExpenseItem(
                                expense = expense,
                                onEdit = {},
                                onDelete = { viewModel.deleteExpense(it) },
                                onReceiptClick = {}
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Statistics & Insights", fontWeight = FontWeight.Bold) },
                actions = {
                    IconButton(onClick = { exportCsv(context, viewModel.generateCsv()) }) {
                        Icon(Icons.Default.Share, contentDescription = "Export CSV")
                    }
                }
            )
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

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp)
            ) {
                // Month Navigation Header (When "This Month" is selected)
                if (currentFilter == TimeFilter.THIS_MONTH) {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(onClick = { viewModel.previousMonth() }) {
                                Icon(Icons.Default.ChevronLeft, contentDescription = "Previous Month")
                            }
                            Text(
                                text = selectedMonthLabel,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            IconButton(onClick = { viewModel.nextMonth() }) {
                                Icon(Icons.Default.ChevronRight, contentDescription = "Next Month")
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                }

                // Expense / Income Toggle
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    SegmentedButton(
                        selected = statsType == "EXPENSE",
                        onClick = { viewModel.setStatsType("EXPENSE") },
                        shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2)
                    ) {
                        Text("Expenses")
                    }
                    SegmentedButton(
                        selected = statsType == "INCOME",
                        onClick = { viewModel.setStatsType("INCOME") },
                        shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2)
                    ) {
                        Text("Income")
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Key Insight Metrics Cards
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Card(
                        modifier = Modifier.weight(1f),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f))
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.AutoMirrored.Filled.ShowChart, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Avg / Day", style = MaterialTheme.typography.labelSmall)
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                "$${String.format(Locale.getDefault(), "%.2f", avgDailySpend)}",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    Card(
                        modifier = Modifier.weight(1f),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.5f))
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.AutoMirrored.Filled.TrendingUp, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Peak", style = MaterialTheme.typography.labelSmall)
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            val peakText = if (peakSpendPoint != null) {
                                "${peakSpendPoint!!.fullLabel} ($${peakSpendPoint!!.amount.toInt()})"
                            } else "None"
                            Text(
                                peakText,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))

                // Trend Chart Title
                val trendTitle = when (currentFilter) {
                    TimeFilter.TODAY -> if (statsType == "INCOME") "Hourly Income Trend (Today)" else "Hourly Spending Trend (Today)"
                    TimeFilter.THIS_MONTH -> if (statsType == "INCOME") "Daily Income Trend (Selected Month)" else "Daily Spending Trend (Selected Month)"
                    TimeFilter.ALL_TIME -> if (statsType == "INCOME") "Monthly Income Trend (All Time)" else "Monthly Spending Trend (All Time)"
                }

                Text(
                    text = trendTitle,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(modifier = Modifier.height(12.dp))

                val maxTrendSpend = trendSpendData.maxOfOrNull { it.amount } ?: 1.0
                val safeMax = if (maxTrendSpend <= 0) 1.0 else maxTrendSpend

                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(190.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(16.dp)
                    ) {
                        Canvas(modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)) {
                            val canvasWidth = size.width
                            val canvasHeight = size.height
                            val barCount = trendSpendData.size.coerceAtLeast(1)
                            val spaceWidth = 3.dp.toPx()
                            val barWidth = ((canvasWidth - (spaceWidth * (barCount - 1))) / barCount).coerceAtLeast(2f)

                            // Draw baseline grid
                            drawLine(
                                color = baselineColor,
                                start = Offset(0f, canvasHeight),
                                end = Offset(canvasWidth, canvasHeight),
                                strokeWidth = 2.dp.toPx()
                            )

                            trendSpendData.forEachIndexed { index, dataPoint ->
                                val spend = dataPoint.amount
                                if (spend > 0) {
                                    val barHeight = ((spend / safeMax) * canvasHeight).toFloat().coerceAtLeast(6.dp.toPx())
                                    val x = index * (barWidth + spaceWidth)
                                    val y = canvasHeight - barHeight
                                    val isPeak = spend == maxTrendSpend && spend > 0

                                    drawRoundRect(
                                        color = if (isPeak) accentPeakColor else primaryBarColor,
                                        topLeft = Offset(x, y),
                                        size = Size(barWidth, barHeight),
                                        cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(6.dp))

                        // X-Axis Labels Row
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            if (trendSpendData.isNotEmpty()) {
                                when (currentFilter) {
                                    TimeFilter.TODAY -> {
                                        listOf("00", "06", "12", "18", "23").forEach { hour ->
                                            Text(hour, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                    }
                                    TimeFilter.THIS_MONTH -> {
                                        val totalDays = trendSpendData.size
                                        listOf("1", "${totalDays / 3}", "${totalDays * 2 / 3}", "$totalDays").forEach { day ->
                                            Text(day, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                    }
                                    TimeFilter.ALL_TIME -> {
                                        listOf("Jan", "Apr", "Jul", "Oct", "Dec").forEach { month ->
                                            Text(month, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))

                // Category Breakdown Pie Chart
                Text(
                    text = if (statsType == "INCOME") "Income by Category" else "Spending by Category",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(modifier = Modifier.height(12.dp))

                if (categoryTotals.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(120.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            "No transactions for this period",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    val totalAmount = categoryTotals.sumOf { it.totalAmount }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(180.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Canvas(modifier = Modifier.size(160.dp)) {
                            var startAngle = -90f
                            categoryTotals.forEach { categoryTotal ->
                                val categoryData = CategoryMap.getCategoryData(categoryTotal.category)
                                val sweepAngle = (categoryTotal.totalAmount.toFloat() / totalAmount.toFloat()) * 360f
                                drawArc(
                                    color = categoryData.color,
                                    startAngle = startAngle,
                                    sweepAngle = sweepAngle,
                                    useCenter = true,
                                    size = Size(size.width, size.height)
                                )
                                startAngle += sweepAngle
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    categoryTotals.forEach { item ->
                        val categoryData = CategoryMap.getCategoryData(item.category)
                        val percentage = if (totalAmount > 0) (item.totalAmount / totalAmount * 100).toInt() else 0
                        val itemCount = filteredExpenses.count {
                            it.category == item.category && (if (statsType == "INCOME") it.type == "INCOME" else it.type != "INCOME")
                        }

                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            onClick = { selectedCategoryForDetails = item.category },
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f))
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(CircleShape)
                                        .background(categoryData.color.copy(alpha = 0.2f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = categoryData.icon,
                                        contentDescription = item.category,
                                        tint = categoryData.color,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(item.category, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium)
                                    Text("$percentage% of total · $itemCount items", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Text(
                                    "$${String.format(Locale.getDefault(), "%.2f", item.totalAmount)}",
                                    fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.bodyLarge
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun exportCsv(context: Context, csvContent: String) {
    try {
        val file = File(context.cacheDir, "expenses_export.csv")
        file.writeText(csvContent)

        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )

        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/csv"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "Expsense Export")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }

        context.startActivity(Intent.createChooser(intent, "Share Expenses CSV"))
    } catch (e: Exception) {
        e.printStackTrace()
    }
}
