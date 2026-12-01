package com.example.drinkinventory.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.drinkinventory.data.repository.DrinkRepository
import com.example.drinkinventory.model.Drink
import com.example.drinkinventory.model.SaveResult
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class InventoryViewModel(
    private val repository: DrinkRepository,
) : ViewModel() {

    /** null = still loading. Room's Flow re-emits automatically after every change. */
    val drinks: StateFlow<List<Drink>?> = repository.observeDrinks()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val _messages = Channel<String>(Channel.BUFFERED)
    val messages: Flow<String> = _messages.receiveAsFlow()

    /** Restock: [amount] is already validated by the dialog. The list updates by itself via Room's Flow. */
    fun addStock(drink: Drink, amount: Int) {
        viewModelScope.launch {
            val message = when (val result = repository.addStock(drink.id, amount)) {
                is SaveResult.Success ->
                    "Added $amount to \"${drink.name}\". Stock is now ${result.drink.quantity}."
                SaveResult.NotFound -> "\"${drink.name}\" no longer exists"
                is SaveResult.Failure -> result.message
                is SaveResult.DuplicateItemId -> "Could not add stock to \"${drink.name}\""
            }
            _messages.send(message)
        }
    }

    /** Called only after the user confirms in the dialog. */
    fun deleteDrink(drink: Drink) {
        viewModelScope.launch {
            val deleted = repository.deleteDrink(drink.id)
            _messages.send(
                if (deleted) "\"${drink.name}\" deleted. Its pickup history is kept."
                else "Could not delete \"${drink.name}\"",
            )
        }
    }
}
