package com.example.pocketplan.ui


import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.Analytics
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Savings
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.ui.graphics.vector.ImageVector

internal data class Destination(
    val title: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

internal val destinations = listOf(
    Destination("Pulpit", Icons.Filled.Home, Icons.Outlined.Home),
    Destination("Statystyki", Icons.Filled.Analytics, Icons.Outlined.Analytics),
    Destination("Cele", Icons.Filled.Savings, Icons.Outlined.Savings),
    Destination("Ustawienia", Icons.Filled.Settings, Icons.Outlined.Settings)
)
