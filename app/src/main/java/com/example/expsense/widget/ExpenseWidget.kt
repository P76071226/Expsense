package com.example.expsense.widget

import android.content.Context
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.color.ColorProvider
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import com.example.expsense.MainActivity
import com.example.expsense.data.AppDatabase
import com.example.expsense.data.ExpenseRepository
import kotlinx.coroutines.flow.first
import java.util.Calendar
import java.util.Locale

class ExpenseWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val database = AppDatabase.getDatabase(context)
        val repository = ExpenseRepository(database.expenseDao(), context)

        // Get bounds for this month
        val calendar = Calendar.getInstance()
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

        val thisMonthExpenses = repository.getExpensesByDateRange(start, end).first()
        val totalAmount = thisMonthExpenses.sumOf { it.amount }
        val monthlyBudget = repository.monthlyBudget.first()

        provideContent {
            Column(
                modifier = GlanceModifier
                    .fillMaxSize()
                    .background(Color(0xFFE8DEF8)) // Light primary container color roughly
                    .padding(16.dp),
                verticalAlignment = Alignment.Top,
                horizontalAlignment = Alignment.Start
            ) {
                Text(
                    text = "This Month",
                    style = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.Medium)
                )
                Spacer(modifier = GlanceModifier.height(4.dp))
                Text(
                    text = "$${String.format(Locale.getDefault(), "%.2f", totalAmount)}",
                    style = TextStyle(fontSize = 24.sp, fontWeight = FontWeight.Bold)
                )

                if (monthlyBudget > 0) {
                    Spacer(modifier = GlanceModifier.height(8.dp))
                    val progress = (totalAmount / monthlyBudget).toFloat().coerceIn(0f, 1f)
                    Text(
                        text = "${(progress * 100).toInt()}% of budget",
                        style = TextStyle(fontSize = 12.sp, color = ColorProvider(day = Color.DarkGray, night = Color.LightGray))
                    )
                }

                Spacer(modifier = GlanceModifier.defaultWeight())

                Row(
                    modifier = GlanceModifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.End
                ) {
                    // Start MainActivity, potentially passing a flag to jump to Add Expense
                    Text(
                        text = "+ ADD",
                        style = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.Bold, color = ColorProvider(day = Color(0xFF6750A4), night = Color(0xFFD0BCFF))),
                        modifier = GlanceModifier.clickable(actionStartActivity<MainActivity>())
                    )
                }
            }
        }
    }
}
