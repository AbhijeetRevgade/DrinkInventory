package com.example.drinkinventory.android.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import com.example.drinkinventory.android.notification.DrinkNotifier
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.SearchOff
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.drinkinventory.android.ui.components.AppScaffold
import com.example.drinkinventory.android.ui.components.EmptyState
import com.example.drinkinventory.android.ui.components.LoadingBox
import com.example.drinkinventory.android.ui.components.formatTimestamp
import com.example.drinkinventory.data.repository.DrinkRepository
import com.example.drinkinventory.model.DrinkField
import com.example.drinkinventory.viewmodel.DrinkFormEvent
import com.example.drinkinventory.viewmodel.DrinkFormViewModel

/**
 * Screen 1 — Add Drink. Also reused for editing when [drinkId] is not null.
 * @param onEditSaved called after a successful edit with the message to show.
 */
@Composable
fun DrinkFormScreen(
    repository: DrinkRepository,
    drinkId: Long?,
    onBack: (() -> Unit)? = null,
    onEditSaved: (String) -> Unit = {},
) {
    val viewModel: DrinkFormViewModel = viewModel(key = "drink-form-${drinkId ?: "new"}") {
        DrinkFormViewModel(repository, drinkId)
    }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val currentOnEditSaved by rememberUpdatedState(onEditSaved)
    val context = LocalContext.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current

    // Close the keyboard before saving so the result message at the bottom is not hidden behind it.
    val onSave: () -> Unit = {
        keyboardController?.hide()
        focusManager.clearFocus()
        viewModel.save()
    }

    // Android 13+: ask once for notification permission when the Add Drink screen opens.
    val notificationPermissionLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { /* result checked when notifying */ }
    var askedForNotifications by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (drinkId == null && !askedForNotifications && !DrinkNotifier.hasPermission(context) &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
        ) {
            askedForNotifications = true
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is DrinkFormEvent.Saved ->
                    if (event.wasEdit) {
                        currentOnEditSaved(event.message)
                    } else {
                        DrinkNotifier.showDrinkAdded(context, event.drinkName, event.itemCode)
                        snackbarHostState.showSnackbar(event.message)
                    }

                is DrinkFormEvent.ShowError -> snackbarHostState.showSnackbar(event.message)
            }
        }
    }

    AppScaffold(
        title = if (state.isEditing) "Edit Drink" else "Add Drink",
        snackbarHostState = snackbarHostState,
        onBack = onBack,
    ) { padding ->
        when {
            state.isLoading -> LoadingBox(Modifier.padding(padding))
            state.notFound -> EmptyState(
                icon = Icons.Filled.SearchOff,
                title = "Drink not found",
                message = "This drink was deleted. Go back to the inventory.",
                modifier = Modifier.padding(padding),
            )

            else -> Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .imePadding()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FormField(
                    label = "Drink name *",
                    value = state.name,
                    onValueChange = viewModel::onNameChange,
                    error = state.errors[DrinkField.NAME],
                    capitalization = KeyboardCapitalization.Words,
                )
                FormField(
                    label = "Item ID *",
                    value = state.itemId,
                    onValueChange = viewModel::onItemIdChange,
                    error = state.errors[DrinkField.ITEM_ID],
                    hint = "Unique. Letters, numbers, - and _",
                    capitalization = KeyboardCapitalization.Characters,
                )
                FormField(
                    label = "Price (₹) *",
                    value = state.price,
                    onValueChange = viewModel::onPriceChange,
                    error = state.errors[DrinkField.PRICE],
                    hint = "e.g. 40 or 40.50",
                    keyboardType = KeyboardType.Decimal,
                )
                FormField(
                    label = "HSN code *",
                    value = state.hsnCode,
                    onValueChange = viewModel::onHsnCodeChange,
                    error = state.errors[DrinkField.HSN_CODE],
                    hint = "2–8 digits. Leading zeros are kept",
                    keyboardType = KeyboardType.Number,
                )
                FormField(
                    label = "Quantity *",
                    value = state.quantity,
                    onValueChange = viewModel::onQuantityChange,
                    error = state.errors[DrinkField.QUANTITY],
                    hint = "Whole number, 0 or more",
                    keyboardType = KeyboardType.Number,
                    imeAction = ImeAction.Done,
                    onDone = onSave,
                )

                OutlinedTextField(
                    value = state.itemCodePreview,
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("Item code (auto-generated)") },
                    placeholder = { Text("HSN:ITEM_ID") },
                    supportingText = { Text("Encoded in the QR code. Updates when HSN or Item ID changes.") },
                    textStyle = MaterialTheme.typography.bodyLarge.copy(fontFamily = FontFamily.Monospace),
                    modifier = Modifier.fillMaxWidth(),
                )

                Text(
                    text = state.createdAt?.let { "Created: ${formatTimestamp(it)}" }
                        ?: "Created timestamp is set automatically when saved.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                Button(
                    onClick = onSave,
                    enabled = !state.isSaving,
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                ) {
                    if (state.isSaving) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                    } else {
                        Text(if (state.isEditing) "Save Changes" else "Add Drink")
                    }
                }
            }
        }
    }
}

@Composable
private fun FormField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    error: String?,
    hint: String? = null,
    keyboardType: KeyboardType = KeyboardType.Text,
    capitalization: KeyboardCapitalization = KeyboardCapitalization.None,
    imeAction: ImeAction = ImeAction.Next,
    onDone: () -> Unit = {},
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        isError = error != null,
        supportingText = (error ?: hint)?.let { text -> { Text(text) } },
        singleLine = true,
        keyboardOptions = KeyboardOptions(
            keyboardType = keyboardType,
            capitalization = capitalization,
            imeAction = imeAction,
        ),
        keyboardActions = KeyboardActions(onDone = { onDone() }),
        modifier = Modifier.fillMaxWidth(),
    )
}
