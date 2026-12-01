package com.example.drinkinventory.android

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.example.drinkinventory.android.navigation.AppNavigation
import com.example.drinkinventory.android.ui.theme.DrinkInventoryTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val repository = (application as DrinkApp).container.repository
        setContent {
            DrinkInventoryTheme {
                AppNavigation(repository)
            }
        }
    }
}
