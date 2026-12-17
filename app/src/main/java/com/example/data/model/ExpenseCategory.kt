package com.example.data.model

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.ElectricBolt
import androidx.compose.material.icons.rounded.LocalGroceryStore
import androidx.compose.material.icons.rounded.MedicalServices
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import com.example.ui.theme.CatEntertainment
import com.example.ui.theme.CatFoodDining
import com.example.ui.theme.CatGroceries
import com.example.ui.theme.CatHealth
import com.example.ui.theme.CatOther
import com.example.ui.theme.CatShopping
import com.example.ui.theme.CatTransport
import com.example.ui.theme.CatUtilities

enum class ExpenseCategory(
    val displayName: String,
    val color: Color,
    val icon: ImageVector,
    val pdfColorInt: Int,
) {
    GROCERIES(
        displayName = "Groceries",
        color = CatGroceries,
        icon = Icons.Rounded.LocalGroceryStore,
        pdfColorInt = 0xFF0E7C61.toInt(),
    ),
    FOOD_DINING(
        displayName = "Food & Dining",
        color = CatFoodDining,
        icon = Icons.Rounded.Restaurant,
        pdfColorInt = 0xFFD96B27.toInt(),
    ),
    TRANSPORT(
        displayName = "Transport",
        color = CatTransport,
        icon = Icons.Rounded.DirectionsCar,
        pdfColorInt = 0xFF2A6F97.toInt(),
    ),
    UTILITIES(
        displayName = "Utilities",
        color = CatUtilities,
        icon = Icons.Rounded.ElectricBolt,
        pdfColorInt = 0xFF6C5CE7.toInt(),
    ),
    HEALTH(
        displayName = "Health",
        color = CatHealth,
        icon = Icons.Rounded.MedicalServices,
        pdfColorInt = 0xFFD6336C.toInt(),
    ),
    SHOPPING(
        displayName = "Shopping",
        color = CatShopping,
        icon = Icons.Rounded.ShoppingBag,
        pdfColorInt = 0xFFB5830E.toInt(),
    ),
    ENTERTAINMENT(
        displayName = "Entertainment",
        color = CatEntertainment,
        icon = Icons.Rounded.Movie,
        pdfColorInt = 0xFF008B8B.toInt(),
    ),
    OTHER(
        displayName = "Other",
        color = CatOther,
        icon = Icons.Rounded.Category,
        pdfColorInt = 0xFF5C6B73.toInt(),
    ),
}
