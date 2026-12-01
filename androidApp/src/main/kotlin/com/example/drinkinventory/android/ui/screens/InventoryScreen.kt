package com.example.drinkinventory.android.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.filled.AddBox
import androidx.compose.material3.OutlinedTextField
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import com.example.drinkinventory.model.DrinkValidator
import com.example.drinkinventory.model.StockAmountResult
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.drinkinventory.android.ui.components.AppScaffold
import com.example.drinkinventory.android.ui.components.EmptyState
import com.example.drinkinventory.android.ui.components.LoadingBox
import com.example.drinkinventory.android.ui.components.QrCodeDialog
import com.example.drinkinventory.android.ui.components.formatPrice
import com.example.drinkinventory.android.ui.components.formatTimestamp
import com.example.drinkinventory.data.repository.DrinkRepository
import com.example.drinkinventory.model.Drink
import com.example.drinkinventory.viewmodel.InventoryViewModel
import kotlinx.coroutines.launch

/** Screen 2 — Inventory: list, view, edit, delete drinks and open their QR codes. */
@Composable
fun InventoryScreen(
    repository: DrinkRepository,
    onAddDrink: () -> Unit,
    onEditDrink: (Long) -> Unit,
    resultMessage: String?,
    onResultMessageShown: () -> Unit,
) {
    val viewModel: InventoryViewModel = viewModel { InventoryViewModel(repository) }
    val drinks by viewModel.drinks.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    var qrDrink by remember { mutableStateOf<Drink?>(null) }
    var drinkToDelete by remember { mutableStateOf<Drink?>(null) }
    var stockDrink by remember { mutableStateOf<Drink?>(null) }

    LaunchedEffect(viewModel) {
        viewModel.messages.collect { snackbarHostState.showSnackbar(it) }
    }
    // Message sent back from the Edit screen (e.g. "Cola updated").
    LaunchedEffect(resultMessage) {
        if (resultMessage != null) {
            onResultMessageShown()
            scope.launch { snackbarHostState.showSnackbar(resultMessage) }
        }
    }

    AppScaffold(
        title = "Inventory",
        snackbarHostState = snackbarHostState,
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = onAddDrink,
                icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                text = { Text("Add Drink") },
            )
        },
    ) { padding ->
        val list = drinks
        when {
            list == null -> LoadingBox(Modifier.padding(padding))
            list.isEmpty() -> EmptyState(
                icon = Icons.Filled.Inventory2,
                title = "No drinks yet",
                message = "Tap \"Add Drink\" to create your first item.",
                modifier = Modifier.padding(padding),
            )

            else -> LazyColumn(
                modifier = Modifier.fillMaxSize().padding(padding),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(list, key = { it.id }) { drink ->
                    DrinkCard(
                        drink = drink,
                        onShowQr = { qrDrink = drink },
                        onAddStock = { stockDrink = drink },
                        onEdit = { onEditDrink(drink.id) },
                        onDelete = { drinkToDelete = drink },
                    )
                }
            }
        }
    }

    qrDrink?.let { drink ->
        QrCodeDialog(
            title = drink.name,
            itemCode = drink.itemCode,
            note = "Scan this on the Scan QR screen to pick up one unit.",
            onDismiss = { qrDrink = null },
        )
    }

    stockDrink?.let { drink ->
        AddStockDialog(
            drink = drink,
            onConfirm = { amount ->
                viewModel.addStock(drink, amount)
                stockDrink = null
            },
            onDismiss = { stockDrink = null },
        )
    }

    drinkToDelete?.let { drink ->
        AlertDialog(
            onDismissRequest = { drinkToDelete = null },
            title = { Text("Delete drink?") },
            text = {
                Text("\"${drink.name}\" (${drink.itemId}) will be removed from inventory. Past pickups stay in history.")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.deleteDrink(drink)
                        drinkToDelete = null
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                ) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { drinkToDelete = null }) { Text("Cancel") } },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DrinkCard(
    drink: Drink,
    onShowQr: () -> Unit,
    onAddStock: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(start = 16.dp, end = 8.dp, top = 16.dp, bottom = 4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(end = 8.dp)) {
                Text(
                    drink.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f),
                )
                StockBadge(drink.quantity)
            }
            DetailLine("Item ID", drink.itemId)
            DetailLine("Item code", drink.itemCode, monospace = true)
            DetailLine("HSN code", drink.hsnCode)
            DetailLine("Price", formatPrice(drink.priceMinor))
            DetailLine("Created", formatTimestamp(drink.createdAt))

            // FlowRow wraps the buttons onto a second line on narrow screens instead of cutting them off.
            FlowRow(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = onShowQr) {
                    Icon(Icons.Filled.QrCode2, contentDescription = null)
                    Text("QR", modifier = Modifier.padding(start = 4.dp))
                }
                TextButton(onClick = onAddStock) {
                    Icon(Icons.Filled.AddBox, contentDescription = null)
                    Text("Add stock", modifier = Modifier.padding(start = 4.dp))
                }
                TextButton(onClick = onEdit) {
                    Icon(Icons.Filled.Edit, contentDescription = null)
                    Text("Edit", modifier = Modifier.padding(start = 4.dp))
                }
                TextButton(
                    onClick = onDelete,
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                ) {
                    Icon(Icons.Filled.Delete, contentDescription = null)
                    Text("Delete", modifier = Modifier.padding(start = 4.dp))
                }
            }
        }
    }
}

/** Asks how many units to add. Stays open and shows an error until the amount is valid. */
@Composable
private fun AddStockDialog(
    drink: Drink,
    onConfirm: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    var amountText by rememberSaveable { mutableStateOf("") }
    var error by rememberSaveable { mutableStateOf<String?>(null) }

    fun submit() {
        when (val result = DrinkValidator.validateStockToAdd(amountText, drink.quantity)) {
            is StockAmountResult.Valid -> onConfirm(result.amount)
            is StockAmountResult.Invalid -> error = result.message
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add stock") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("${drink.name} (${drink.itemId}) - current stock: ${drink.quantity}")
                OutlinedTextField(
                    value = amountText,
                    onValueChange = {
                        amountText = it
                        error = null // clear the error while typing
                    },
                    label = { Text("Units to add") },
                    isError = error != null,
                    supportingText = { Text(error ?: "Whole number, at least 1") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { submit() }),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = { TextButton(onClick = { submit() }) { Text("Add") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun StockBadge(quantity: Int) {
    val outOfStock = quantity == 0
    Surface(
        shape = RoundedCornerShape(50),
        color = if (outOfStock) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.primaryContainer,
        contentColor = if (outOfStock) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onPrimaryContainer,
    ) {
        Text(
            if (outOfStock) "Out of stock" else "Stock: $quantity",
            style = MaterialTheme.typography.labelLarge,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
        )
    }
}

@Composable
internal fun DetailLine(label: String, value: String, monospace: Boolean = false) {
    Row(Modifier.padding(top = 2.dp)) {
        Text(
            "$label: ",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            value,
            style = MaterialTheme.typography.bodyMedium,
            fontFamily = if (monospace) FontFamily.Monospace else null,
        )
    }
}
