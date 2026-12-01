package com.example.drinkinventory.android.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.drinkinventory.android.ui.components.AppScaffold
import com.example.drinkinventory.android.ui.components.EmptyState
import com.example.drinkinventory.android.ui.components.LoadingBox
import com.example.drinkinventory.android.ui.components.QrCodeDialog
import com.example.drinkinventory.android.ui.components.formatTimestamp
import com.example.drinkinventory.data.repository.DrinkRepository
import com.example.drinkinventory.model.Pickup
import com.example.drinkinventory.viewmodel.PickupHistoryViewModel

/** Screen 4 — Pickup History, most recent first. Uses snapshot data, so it survives edits/deletes. */
@Composable
fun PickupHistoryScreen(repository: DrinkRepository) {
    val viewModel: PickupHistoryViewModel = viewModel { PickupHistoryViewModel(repository) }
    val pickups by viewModel.pickups.collectAsStateWithLifecycle()
    var qrPickup by remember { mutableStateOf<Pickup?>(null) }

    AppScaffold(title = "Pickup History") { padding ->
        val list = pickups
        when {
            list == null -> LoadingBox(Modifier.padding(padding))
            list.isEmpty() -> EmptyState(
                icon = Icons.Filled.History,
                title = "No pickups yet",
                message = "Successful scans on the Scan QR screen will appear here.",
                modifier = Modifier.padding(padding),
            )

            else -> LazyColumn(
                modifier = Modifier.fillMaxSize().padding(padding),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item {
                    Text(
                        "${list.size} pickup${if (list.size == 1) "" else "s"} · newest first",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                items(list, key = { it.id }) { pickup ->
                    PickupCard(pickup = pickup, onShowQr = { qrPickup = pickup })
                }
            }
        }
    }

    qrPickup?.let { pickup ->
        QrCodeDialog(
            title = pickup.drinkName,
            itemCode = pickup.itemCode,
            note = "This is the code that was scanned. If the drink's HSN code or Item ID was changed later, this old code no longer matches.",
            onDismiss = { qrPickup = null },
        )
    }
}

@Composable
private fun PickupCard(pickup: Pickup, onShowQr: () -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(start = 16.dp, end = 8.dp, top = 16.dp, bottom = 4.dp)) {
            Text(pickup.drinkName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            DetailLine("Item ID", pickup.itemId)
            DetailLine("Scanned code", pickup.itemCode, monospace = true)
            DetailLine("Quantity", pickup.quantity.toString())
            DetailLine("Picked up", formatTimestamp(pickup.pickedUpAt))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = onShowQr) {
                    Icon(Icons.Filled.QrCode2, contentDescription = null)
                    Text("View QR", modifier = Modifier.padding(start = 4.dp))
                }
            }
        }
    }
}
