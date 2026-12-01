package com.example.drinkinventory.android.navigation

import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.drinkinventory.android.ui.screens.DrinkFormScreen
import com.example.drinkinventory.android.ui.screens.InventoryScreen
import com.example.drinkinventory.android.ui.screens.PickupHistoryScreen
import com.example.drinkinventory.android.ui.screens.ScanScreen
import com.example.drinkinventory.data.repository.DrinkRepository

object Routes {
    const val ADD = "add"
    const val INVENTORY = "inventory"
    const val SCAN = "scan"
    const val HISTORY = "history"
    const val EDIT = "edit/{drinkId}"
    fun edit(drinkId: Long) = "edit/$drinkId"
}

private const val RESULT_MESSAGE_KEY = "result_message"

private data class Tab(val route: String, val label: String, val icon: ImageVector)

private val tabs = listOf(
    Tab(Routes.ADD, "Add Drink", Icons.Filled.AddCircle),
    Tab(Routes.INVENTORY, "Inventory", Icons.Filled.Inventory2),
    Tab(Routes.SCAN, "Scan QR", Icons.Filled.QrCodeScanner),
    Tab(Routes.HISTORY, "History", Icons.Filled.History),
)

/** Bottom navigation with the 4 screens; Edit is a sub-screen of Inventory. */
@Composable
fun AppNavigation(repository: DrinkRepository) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route

    Scaffold(
        bottomBar = {
            NavigationBar {
                tabs.forEach { tab ->
                    val selected = currentRoute == tab.route ||
                        (tab.route == Routes.INVENTORY && currentRoute == Routes.EDIT)
                    NavigationBarItem(
                        selected = selected,
                        onClick = { navController.openTab(tab.route) },
                        icon = { Icon(tab.icon, contentDescription = null) },
                        label = { Text(tab.label) },
                    )
                }
            }
        },
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = Routes.INVENTORY,
            modifier = Modifier.padding(bottom = innerPadding.calculateBottomPadding()),
        ) {
            composable(Routes.ADD) {
                DrinkFormScreen(repository = repository, drinkId = null)
            }

            composable(Routes.INVENTORY) { entry ->
                val message by entry.savedStateHandle
                    .getStateFlow<String?>(RESULT_MESSAGE_KEY, null)
                    .collectAsStateWithLifecycle()
                InventoryScreen(
                    repository = repository,
                    onAddDrink = { navController.openTab(Routes.ADD) },
                    onEditDrink = { id -> navController.navigate(Routes.edit(id)) },
                    resultMessage = message,
                    onResultMessageShown = { entry.savedStateHandle[RESULT_MESSAGE_KEY] = null },
                )
            }

            composable(
                route = Routes.EDIT,
                arguments = listOf(navArgument("drinkId") { type = NavType.LongType }),
            ) { entry ->
                val drinkId = entry.arguments?.getLong("drinkId") ?: return@composable
                DrinkFormScreen(
                    repository = repository,
                    drinkId = drinkId,
                    onBack = { navController.popBackStack() },
                    onEditSaved = { message ->
                        // Hand the success message back to Inventory, then go back.
                        navController.previousBackStackEntry?.savedStateHandle?.set(RESULT_MESSAGE_KEY, message)
                        navController.popBackStack()
                    },
                )
            }

            composable(Routes.SCAN) { ScanScreen(repository) }

            composable(Routes.HISTORY) { PickupHistoryScreen(repository) }
        }
    }
}

/** Standard bottom-tab navigation: one copy of each tab, state restored when you come back. */
private fun NavHostController.openTab(route: String) {
    navigate(route) {
        popUpTo(graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}
