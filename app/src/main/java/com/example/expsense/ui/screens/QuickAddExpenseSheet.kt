package com.example.expsense.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.expsense.data.Expense
import com.example.expsense.ui.CategoryMap
import com.example.expsense.ui.ExpenseViewModel
import kotlinx.coroutines.launch
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuickAddExpenseSheet(
    viewModel: ExpenseViewModel,
    onDismiss: () -> Unit,
    onSaveSuccess: (Expense, Long) -> Unit,
    onSaveError: (String) -> Unit
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var type by remember { mutableStateOf("EXPENSE") }
    var amountText by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("Food") }
    var expandedCategoryMenu by remember { mutableStateOf(false) }

    var isDetailsExpanded by remember { mutableStateOf(false) }
    var selectedDateMillis by remember { mutableStateOf(System.currentTimeMillis()) }
    var showDatePicker by remember { mutableStateOf(false) }
    var isRecurring by remember { mutableStateOf(false) }
    var frequency by remember { mutableStateOf("MONTHLY") }
    var receiptPath by remember { mutableStateOf<String?>(null) }

    var errorMessage by remember { mutableStateOf<String?>(null) }
    var isSubmitting by remember { mutableStateOf(false) }
    var showDiscardConfirmDialog by remember { mutableStateOf(false) }

    val amountFocusRequester = remember { FocusRequester() }

    val recentCategoriesFlow by viewModel.recentCategories.collectAsState()
    val defaultCategories = listOf("Food", "Transport", "Bills", "Entertainment", "Shopping", "Household", "Health", "Study", "Other")

    val quickSelectCategories = remember(recentCategoriesFlow) {
        val merged = (recentCategoriesFlow + defaultCategories).distinct()
        merged.take(3)
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        uri?.let {
            try {
                val inputStream = context.contentResolver.openInputStream(it)
                val file = File(context.filesDir, "receipt_${System.currentTimeMillis()}.jpg")
                val outputStream = FileOutputStream(file)
                inputStream?.copyTo(outputStream)
                inputStream?.close()
                outputStream.close()
                receiptPath = file.absolutePath
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    val isDraftModified = amountText.isNotEmpty() ||
            description.isNotEmpty() ||
            selectedCategory != "Food" ||
            type != "EXPENSE" ||
            isRecurring ||
            receiptPath != null

    fun requestDismiss() {
        if (isDraftModified && !isSubmitting) {
            showDiscardConfirmDialog = true
        } else {
            coroutineScope.launch {
                sheetState.hide()
                onDismiss()
            }
        }
    }

    LaunchedEffect(Unit) {
        amountFocusRequester.requestFocus()
    }

    if (showDiscardConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showDiscardConfirmDialog = false },
            title = { Text("Discard transaction?") },
            text = { Text("You have unsaved changes. Are you sure you want to discard them?") },
            confirmButton = {
                TextButton(onClick = {
                    showDiscardConfirmDialog = false
                    coroutineScope.launch {
                        sheetState.hide()
                        onDismiss()
                    }
                }) {
                    Text("Discard", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDiscardConfirmDialog = false }) {
                    Text("Keep Editing")
                }
            }
        )
    }

    ModalBottomSheet(
        onDismissRequest = { requestDismiss() },
        sheetState = sheetState,
        dragHandle = { BottomSheetDefaults.DragHandle() },
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .navigationBarsPadding()
        ) {
            // Header Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Add Transaction",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                IconButton(onClick = { requestDismiss() }) {
                    Icon(Icons.Default.Close, contentDescription = "Close")
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState())
            ) {
                Spacer(modifier = Modifier.height(12.dp))

                // Type Selector (Expense vs Income)
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    SegmentedButton(
                        selected = type == "EXPENSE",
                        onClick = { type = "EXPENSE" },
                        shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2)
                    ) {
                        Text("Expense")
                    }
                    SegmentedButton(
                        selected = type == "INCOME",
                        onClick = { type = "INCOME" },
                        shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2)
                    ) {
                        Text("Income")
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Amount Input
                OutlinedTextField(
                    value = amountText,
                    onValueChange = {
                        amountText = it
                        errorMessage = null
                    },
                    label = { Text("Amount") },
                    leadingIcon = { Icon(Icons.Default.AttachMoney, contentDescription = null) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    isError = errorMessage != null,
                    supportingText = {
                        if (errorMessage != null) {
                            Text(errorMessage!!, color = MaterialTheme.colorScheme.error)
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(amountFocusRequester),
                    singleLine = true
                )

                Spacer(modifier = Modifier.height(12.dp))

                // Quick Select Categories (Top 3)
                Text(
                    text = "Category",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(6.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    quickSelectCategories.forEach { category ->
                        val catData = CategoryMap.getCategoryData(category)
                        FilterChip(
                            selected = selectedCategory == category,
                            onClick = { selectedCategory = category },
                            leadingIcon = {
                                Icon(
                                    imageVector = catData.icon,
                                    contentDescription = null,
                                    tint = catData.color,
                                    modifier = Modifier.size(18.dp)
                                )
                            },
                            label = { Text(category, maxLines = 1) }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Full Category Dropdown Picker
                ExposedDropdownMenuBox(
                    expanded = expandedCategoryMenu,
                    onExpandedChange = { expandedCategoryMenu = !expandedCategoryMenu }
                ) {
                    OutlinedTextField(
                        value = selectedCategory,
                        onValueChange = { selectedCategory = it },
                        readOnly = false,
                        label = { Text("All Categories") },
                        leadingIcon = {
                            val catData = CategoryMap.getCategoryData(selectedCategory)
                            Icon(
                                imageVector = catData.icon,
                                contentDescription = null,
                                tint = catData.color
                            )
                        },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expandedCategoryMenu) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .menuAnchor(MenuAnchorType.PrimaryEditable),
                        singleLine = true
                    )
                    val filteredCats = defaultCategories.filter {
                        it.contains(selectedCategory, ignoreCase = true) && it != selectedCategory
                    }
                    if (filteredCats.isNotEmpty()) {
                        ExposedDropdownMenu(
                            expanded = expandedCategoryMenu,
                            onDismissRequest = { expandedCategoryMenu = false }
                        ) {
                            filteredCats.forEach { category ->
                                val catData = CategoryMap.getCategoryData(category)
                                DropdownMenuItem(
                                    leadingIcon = {
                                        Icon(
                                            imageVector = catData.icon,
                                            contentDescription = null,
                                            tint = catData.color,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    },
                                    text = { Text(category) },
                                    onClick = {
                                        selectedCategory = category
                                        expandedCategoryMenu = false
                                    }
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Date & Note Expandable Header Row
                OutlinedCard(
                    modifier = Modifier.fillMaxWidth(),
                    onClick = { isDetailsExpanded = !isDetailsExpanded }
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    Icons.Default.DateRange,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                val dateStr = SimpleDateFormat("MMM dd, yyyy", Locale.getDefault()).format(Date(selectedDateMillis))
                                val summaryNote = if (description.isNotBlank()) " · $description" else ""
                                Text(
                                    text = "Date & note · $dateStr$summaryNote",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            Icon(
                                imageVector = if (isDetailsExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                contentDescription = "Toggle Details"
                            )
                        }

                        // Expanded Area: Date Picker, Note, Recurring & Receipt
                        AnimatedVisibility(visible = isDetailsExpanded) {
                            Column(modifier = Modifier.padding(top = 12.dp)) {
                                HorizontalDivider()
                                Spacer(modifier = Modifier.height(12.dp))

                                // Date Selection
                                OutlinedTextField(
                                    value = SimpleDateFormat("MMM dd, yyyy", Locale.getDefault()).format(Date(selectedDateMillis)),
                                    onValueChange = {},
                                    readOnly = true,
                                    label = { Text("Date") },
                                    trailingIcon = {
                                        IconButton(onClick = { showDatePicker = true }) {
                                            Icon(Icons.Default.DateRange, contentDescription = "Select Date")
                                        }
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                )

                                Spacer(modifier = Modifier.height(12.dp))

                                // Description / Note Input
                                OutlinedTextField(
                                    value = description,
                                    onValueChange = { description = it },
                                    label = { Text("Note / Description") },
                                    modifier = Modifier.fillMaxWidth(),
                                    singleLine = true
                                )

                                Spacer(modifier = Modifier.height(12.dp))

                                // Recurring Transaction Toggle
                                Card(
                                    modifier = Modifier.fillMaxWidth(),
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f))
                                ) {
                                    Column(modifier = Modifier.padding(12.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Icon(Icons.Default.Repeat, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                                Spacer(modifier = Modifier.width(8.dp))
                                                Text("Recurring Transaction", style = MaterialTheme.typography.bodyMedium)
                                            }
                                            Switch(
                                                checked = isRecurring,
                                                onCheckedChange = { isRecurring = it }
                                            )
                                        }

                                        if (isRecurring) {
                                            Spacer(modifier = Modifier.height(8.dp))
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                listOf("DAILY", "WEEKLY", "MONTHLY").forEach { freq ->
                                                    FilterChip(
                                                        selected = frequency == freq,
                                                        onClick = { frequency = freq },
                                                        label = { Text(freq.lowercase().replaceFirstChar { it.titlecase() }) }
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }

                                Spacer(modifier = Modifier.height(12.dp))

                                // Receipt Photo Section
                                OutlinedCard(modifier = Modifier.fillMaxWidth()) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(12.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(Icons.Default.Image, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text(
                                                text = if (receiptPath == null) "Attach Receipt Photo" else "Receipt Attached ✓",
                                                style = MaterialTheme.typography.bodyMedium
                                            )
                                        }
                                        TextButton(onClick = { photoPickerLauncher.launch("image/*") }) {
                                            Text(if (receiptPath == null) "Select" else "Change")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                if (showDatePicker) {
                    val datePickerState = rememberDatePickerState(initialSelectedDateMillis = selectedDateMillis)
                    DatePickerDialog(
                        onDismissRequest = { showDatePicker = false },
                        confirmButton = {
                            TextButton(onClick = {
                                datePickerState.selectedDateMillis?.let { selectedUtcMillis ->
                                    val utcCal = Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC")).apply {
                                        timeInMillis = selectedUtcMillis
                                    }
                                    val localCal = Calendar.getInstance().apply {
                                        set(Calendar.YEAR, utcCal.get(Calendar.YEAR))
                                        set(Calendar.MONTH, utcCal.get(Calendar.MONTH))
                                        set(Calendar.DAY_OF_MONTH, utcCal.get(Calendar.DAY_OF_MONTH))
                                    }
                                    selectedDateMillis = localCal.timeInMillis
                                }
                                showDatePicker = false
                            }) {
                                Text("OK")
                            }
                        },
                        dismissButton = {
                            TextButton(onClick = { showDatePicker = false }) {
                                Text("Cancel")
                            }
                        }
                    ) {
                        DatePicker(state = datePickerState)
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))
            }

            // Fixed Save Button at the Bottom
            Button(
                onClick = {
                    val parsedAmount = amountText.toDoubleOrNull()
                    val isValidDecimal = amountText.matches(Regex("^\\d+(\\.\\d{1,2})?$"))

                    if (parsedAmount == null || parsedAmount <= 0.0 || !isValidDecimal) {
                        errorMessage = "Enter an amount greater than 0 with up to 2 decimal places."
                        return@Button
                    }

                    isSubmitting = true
                    coroutineScope.launch {
                        try {
                            val newExpense = Expense(
                                id = 0,
                                amount = parsedAmount,
                                category = selectedCategory,
                                date = selectedDateMillis,
                                description = description,
                                type = type,
                                isRecurring = isRecurring,
                                frequency = if (isRecurring) frequency else "NONE",
                                receiptPath = receiptPath
                            )
                            val newRowId = viewModel.addExpenseAndGetId(newExpense)
                            sheetState.hide()
                            onSaveSuccess(newExpense, newRowId)
                        } catch (e: Exception) {
                            isSubmitting = false
                            onSaveError("Couldn't save transaction. Try again.")
                        }
                    }
                },
                enabled = !isSubmitting,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .padding(bottom = 16.dp)
            ) {
                if (isSubmitting) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(24.dp),
                        color = MaterialTheme.colorScheme.onPrimary,
                        strokeWidth = 2.dp
                    )
                } else {
                    Text("Save Transaction", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
