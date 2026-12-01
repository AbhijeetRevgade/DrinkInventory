package com.example.drinkinventory.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.drinkinventory.data.repository.DrinkRepository
import com.example.drinkinventory.model.Pickup
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn

class PickupHistoryViewModel(
    repository: DrinkRepository,
) : ViewModel() {

    /** Most recent first (ordered in the SQL query). null = still loading. */
    val pickups: StateFlow<List<Pickup>?> = repository.observePickups()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
}
