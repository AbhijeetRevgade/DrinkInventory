package com.example.drinkinventory.android.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.NoPhotography
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.drinkinventory.android.camera.CameraPreview
import com.example.drinkinventory.android.camera.rememberScanSound
import com.example.drinkinventory.android.ui.components.AppScaffold
import com.example.drinkinventory.data.repository.DrinkRepository
import com.example.drinkinventory.model.PickupOutcome
import com.example.drinkinventory.viewmodel.ScanUiState
import com.example.drinkinventory.viewmodel.ScanViewModel

/** Screen 3 — Scan QR: camera + ML Kit; each deliberate scan picks up exactly one unit. */
@Composable
fun ScanScreen(repository: DrinkRepository) {
    val viewModel: ScanViewModel = viewModel { ScanViewModel(repository) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scanSound = rememberScanSound()

    // Beep once per finished scan: normal beep on success, error tone otherwise.
    LaunchedEffect(viewModel) {
        viewModel.scanCompleted.collect { outcome ->
            if (outcome is PickupOutcome.Success) scanSound.success() else scanSound.error()
        }
    }

    fun isCameraGranted() =
        ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED

    var hasPermission by remember { mutableStateOf(isCameraGranted()) }
    var askedOnce by rememberSaveable { mutableStateOf(false) }
    var cameraError by remember { mutableStateOf<String?>(null) }

    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        hasPermission = granted
        askedOnce = true
    }

    // Ask automatically the first time the screen opens.
    LaunchedEffect(Unit) {
        if (!hasPermission && !askedOnce) permissionLauncher.launch(Manifest.permission.CAMERA)
    }
    // Re-check when coming back from system Settings.
    LifecycleResumeEffect(Unit) {
        hasPermission = isCameraGranted()
        onPauseOrDispose { }
    }

    AppScaffold(title = "Scan QR") { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color.Black),
                contentAlignment = Alignment.Center,
            ) {
                when {
                    !hasPermission -> PermissionMessage(
                        askedOnce = askedOnce,
                        onRequest = { permissionLauncher.launch(Manifest.permission.CAMERA) },
                        onOpenSettings = {
                            context.startActivity(
                                Intent(
                                    Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                    Uri.fromParts("package", context.packageName, null),
                                ),
                            )
                        },
                    )

                    cameraError != null -> Text(
                        cameraError!!,
                        color = Color.White,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(24.dp),
                    )

                    else -> {
                        CameraPreview(
                            scanningEnabled = state is ScanUiState.Ready,
                            onQrCodeDetected = viewModel::onQrCodeDetected,
                            onCameraError = { cameraError = it },
                            modifier = Modifier.fillMaxSize(),
                        )
                        // Simple aiming frame.
                        Box(
                            Modifier
                                .fillMaxSize(0.65f)
                                .border(3.dp, Color.White.copy(alpha = 0.8f), RoundedCornerShape(16.dp)),
                        )
                    }
                }
            }

            ScanStatusCard(state = state, onScanNext = viewModel::scanNext)
        }
    }
}

@Composable
private fun PermissionMessage(askedOnce: Boolean, onRequest: () -> Unit, onOpenSettings: () -> Unit) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.padding(24.dp),
    ) {
        Icon(Icons.Filled.NoPhotography, contentDescription = null, tint = Color.White, modifier = Modifier.size(48.dp))
        Text(
            if (askedOnce) "Camera permission denied.\nThe scanner needs the camera to read QR codes."
            else "Camera permission is needed to scan QR codes.",
            color = Color.White,
            textAlign = TextAlign.Center,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = onRequest) { Text("Allow camera") }
            if (askedOnce) {
                OutlinedButton(onClick = onOpenSettings) { Text("Open settings", color = Color.White) }
            }
        }
    }
}

@Composable
private fun ScanStatusCard(state: ScanUiState, onScanNext: () -> Unit) {
    when (state) {
        ScanUiState.Ready -> StatusCard(
            icon = Icons.Filled.QrCodeScanner,
            title = "Ready to scan",
            lines = listOf("Point the camera at a drink's QR code. Each scan picks up one unit."),
        )

        ScanUiState.Processing -> Card(Modifier.fillMaxWidth()) {
            Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 3.dp)
                Text("Recording pickup…", modifier = Modifier.padding(start = 16.dp))
            }
        }

        is ScanUiState.Result -> {
            val unchanged = "Stock and pickup history were not changed."
            when (val outcome = state.outcome) {
                is PickupOutcome.Success -> StatusCard(
                    icon = Icons.Filled.CheckCircle,
                    title = "Picked up: ${outcome.drinkName}",
                    lines = listOf(
                        "Item ID: ${outcome.itemId}",
                        "Remaining stock: ${outcome.remainingStock}",
                    ),
                    buttonText = "Scan next",
                    onButton = onScanNext,
                )

                is PickupOutcome.InvalidCode -> StatusCard(
                    icon = Icons.Filled.Error,
                    isError = true,
                    title = "Invalid QR code",
                    lines = listOf(
                        "This is not a drink item code (expected HSN:ITEM_ID).",
                        "Scanned: \"${outcome.rawValue.take(60)}\"",
                        unchanged,
                    ),
                    buttonText = "Scan again",
                    onButton = onScanNext,
                )

                is PickupOutcome.UnknownItem -> StatusCard(
                    icon = Icons.Filled.Error,
                    isError = true,
                    title = "Unknown item",
                    lines = listOf("No drink in inventory has item code ${outcome.itemCode}.", unchanged),
                    buttonText = "Scan again",
                    onButton = onScanNext,
                )

                is PickupOutcome.OutOfStock -> StatusCard(
                    icon = Icons.Filled.Error,
                    isError = true,
                    title = "Out of stock",
                    lines = listOf("${outcome.drinkName} has no units left.", unchanged),
                    buttonText = "Scan again",
                    onButton = onScanNext,
                )

                is PickupOutcome.Failure -> StatusCard(
                    icon = Icons.Filled.Error,
                    isError = true,
                    title = "Save failed",
                    lines = listOf(outcome.message, unchanged),
                    buttonText = "Try again",
                    onButton = onScanNext,
                )
            }
        }
    }
}

@Composable
private fun StatusCard(
    icon: ImageVector,
    title: String,
    lines: List<String>,
    isError: Boolean = false,
    buttonText: String? = null,
    onButton: () -> Unit = {},
) {
    val colors = if (isError) {
        CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.errorContainer,
            contentColor = MaterialTheme.colorScheme.onErrorContainer,
        )
    } else {
        CardDefaults.cardColors()
    }
    Card(Modifier.fillMaxWidth(), colors = colors) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    icon,
                    contentDescription = null,
                    tint = if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                )
                Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(start = 8.dp))
            }
            lines.forEach { Text(it, style = MaterialTheme.typography.bodyMedium) }
            if (buttonText != null) {
                Button(onClick = onButton, modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
                    Text(buttonText)
                }
            }
        }
    }
}
