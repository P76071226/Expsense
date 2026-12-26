package com.example.expsense.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "expenses")
data class Expense(
    @PrimaryKey(autoGenerate = true)
    val id: Int = 0,
    val amount: Double,
    val category: String,
    val date: Long, // timestamp
    val description: String,
    val type: String = "EXPENSE", // "EXPENSE" or "INCOME"
    val isRecurring: Boolean = false,
    val frequency: String = "NONE", // "NONE", "DAILY", "WEEKLY", "MONTHLY"
    val receiptPath: String? = null
)
