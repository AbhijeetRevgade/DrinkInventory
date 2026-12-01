package com.example.drinkinventory.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.drinkinventory.data.repository.DrinkRepository
import com.example.drinkinventory.model.DrinkField
import com.example.drinkinventory.model.DrinkFormValues
import com.example.drinkinventory.model.DrinkValidator
import com.example.drinkinventory.model.ItemCode
import com.example.drinkinventory.model.Price
import com.example.drinkinventory.model.SaveResult
import com.example.drinkinventory.model.ValidationResult
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class DrinkFormUiState(
    val name: String = "",
    val itemId: String = "",
    val price: String = "",
    val hsnCode: String = "",
    val quantity: String = "",
    val createdAt: Long? = null,
    val errors: Map<DrinkField, String> = emptyMap(),
    val isEditing: Boolean = false,
    val isLoading: Boolean = false,
    val isSaving: Boolean = false,
    val notFound: Boolean = false,
) {
    /** Live preview of the code that will be saved and put in the QR code. */
    val itemCodePreview: String
        get() {
            val hsn = hsnCode.trim()
            val id = itemId.trim()
            return if (hsn.isNotEmpty() && id.isNotEmpty()) ItemCode.build(hsn, id) else ""
        }
}

/** One-time events (shown once, e.g. as a snackbar), unlike state which is re-rendered. */
sealed interface DrinkFormEvent {
    data class Saved(
        val message: String,
        val wasEdit: Boolean,
        val drinkName: String,
        val itemCode: String,
    ) : DrinkFormEvent
    data class ShowError(val message: String) : DrinkFormEvent
}

/**
 * Shared by "Add Drink" (drinkId == null) and "Edit Drink" (drinkId != null),
 * so both use exactly the same form and validation.
 */
class DrinkFormViewModel(
    private val repository: DrinkRepository,
    private val drinkId: Long?,
) : ViewModel() {

    private val _state = MutableStateFlow(
        DrinkFormUiState(isEditing = drinkId != null, isLoading = drinkId != null),
    )
    val state: StateFlow<DrinkFormUiState> = _state.asStateFlow()

    private val _events = Channel<DrinkFormEvent>(Channel.BUFFERED)
    val events: Flow<DrinkFormEvent> = _events.receiveAsFlow()

    init {
        if (drinkId != null) loadDrink(drinkId)
    }

    private fun loadDrink(id: Long) {
        viewModelScope.launch {
            val drink = repository.getDrink(id)
            _state.update {
                if (drink == null) {
                    it.copy(isLoading = false, notFound = true)
                } else {
                    it.copy(
                        name = drink.name,
                        itemId = drink.itemId,
                        price = Price.format(drink.priceMinor),
                        hsnCode = drink.hsnCode,
                        quantity = drink.quantity.toString(),
                        createdAt = drink.createdAt,
                        isLoading = false,
                    )
                }
            }
        }
    }

    // Each change clears that field's error so the message disappears while typing.
    fun onNameChange(value: String) = _state.update { it.copy(name = value, errors = it.errors - DrinkField.NAME) }
    fun onItemIdChange(value: String) = _state.update { it.copy(itemId = value, errors = it.errors - DrinkField.ITEM_ID) }
    fun onPriceChange(value: String) = _state.update { it.copy(price = value, errors = it.errors - DrinkField.PRICE) }
    fun onHsnCodeChange(value: String) = _state.update { it.copy(hsnCode = value, errors = it.errors - DrinkField.HSN_CODE) }
    fun onQuantityChange(value: String) = _state.update { it.copy(quantity = value, errors = it.errors - DrinkField.QUANTITY) }

    fun save() {
        val current = _state.value
        if (current.isSaving || current.isLoading || current.notFound) return

        val values = DrinkFormValues(current.name, current.itemId, current.price, current.hsnCode, current.quantity)
        when (val validation = DrinkValidator.validate(values)) {
            is ValidationResult.Invalid -> {
                _state.update { it.copy(errors = validation.errors) }
                _events.trySend(DrinkFormEvent.ShowError(validation.errors.values.first()))
            }

            is ValidationResult.Valid -> {
                _state.update { it.copy(isSaving = true) }
                viewModelScope.launch {
                    val input = validation.input
                    val result = if (drinkId == null) {
                        repository.addDrink(input)
                    } else {
                        repository.updateDrink(drinkId, input)
                    }
                    handleSaveResult(result)
                }
            }
        }
    }

    private fun handleSaveResult(result: SaveResult) {
        when (result) {
            is SaveResult.Success -> {
                val drink = result.drink
                if (drinkId == null) {
                    _state.value = DrinkFormUiState() // clear the form for the next drink
                    _events.trySend(
                        DrinkFormEvent.Saved(
                            message = "\"${drink.name}\" added (item code ${drink.itemCode})",
                            wasEdit = false,
                            drinkName = drink.name,
                            itemCode = drink.itemCode,
                        ),
                    )
                } else {
                    _state.update { it.copy(isSaving = false, itemId = drink.itemId, hsnCode = drink.hsnCode) }
                    _events.trySend(
                        DrinkFormEvent.Saved(
                            message = "\"${drink.name}\" updated (item code ${drink.itemCode})",
                            wasEdit = true,
                            drinkName = drink.name,
                            itemCode = drink.itemCode,
                        ),
                    )
                }
            }

            is SaveResult.DuplicateItemId -> {
                val message = "Item ID \"${result.itemId}\" already exists"
                _state.update { it.copy(isSaving = false, errors = it.errors + (DrinkField.ITEM_ID to message)) }
                _events.trySend(DrinkFormEvent.ShowError(message))
            }

            SaveResult.NotFound -> {
                _state.update { it.copy(isSaving = false, notFound = true) }
                _events.trySend(DrinkFormEvent.ShowError("This drink no longer exists"))
            }

            is SaveResult.Failure -> {
                _state.update { it.copy(isSaving = false) }
                _events.trySend(DrinkFormEvent.ShowError(result.message))
            }
        }
    }
}
