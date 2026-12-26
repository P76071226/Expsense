package com.example.expsense.ui

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AttachMoney
import androidx.compose.material.icons.filled.Commute
import androidx.compose.material.icons.filled.Fastfood
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LocalActivity
import androidx.compose.material.icons.filled.MedicalServices
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector

data class CategoryIconData(
    val icon: ImageVector,
    val color: Color
)

object CategoryMap {
    val map = mapOf(
        "Food" to CategoryIconData(Icons.Default.Fastfood, Color(0xFFE57373)),
        "Transport" to CategoryIconData(Icons.Default.Commute, Color(0xFF64B5F6)),
        "Bills" to CategoryIconData(Icons.Default.Receipt, Color(0xFF81C784)),
        "Entertainment" to CategoryIconData(Icons.Default.LocalActivity, Color(0xFFBA68C8)),
        "Shopping" to CategoryIconData(Icons.Default.ShoppingBag, Color(0xFFFF8A65)),
        "Household" to CategoryIconData(Icons.Default.Home, Color(0xFF26A69A)),
        "Health" to CategoryIconData(Icons.Default.MedicalServices, Color(0xFFEC407A)),
        "Study" to CategoryIconData(Icons.Default.School, Color(0xFF5C6BC0)),
        "Other" to CategoryIconData(Icons.Default.AttachMoney, Color(0xFFA1887F))
    )

    fun getCategoryData(category: String): CategoryIconData {
        return map[category] ?: CategoryIconData(Icons.Default.AttachMoney, Color(0xFFA1887F))
    }
}
