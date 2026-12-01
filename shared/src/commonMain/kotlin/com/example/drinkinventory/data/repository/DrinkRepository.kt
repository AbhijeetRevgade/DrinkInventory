package com.example.drinkinventory.data.repository

import com.example.drinkinventory.model.Drink
import com.example.drinkinventory.model.DrinkInput
import com.example.drinkinventory.model.Pickup
import com.example.drinkinventory.model.PickupOutcome
import com.example.drinkinventory.model.SaveResult
import kotlinx.coroutines.flow.Flow

/**
 * The only door ViewModels use to reach data. Today it is backed by Room
 * ([LocalDrinkRepository]); later it can be backed by Room + an API.
 */
interface DrinkRepository {
    fun observeDrinks(): Flow<List<Drink>>
    fun observePickups(): Flow<List<Pickup>>

    suspend fun getDrink(id: Long): Drink?
    suspend fun addDrink(input: DrinkInput): SaveResult
    suspend fun updateDrink(id: Long, input: DrinkInput): SaveResult
    suspend fun deleteDrink(id: Long): Boolean

    /** Increases a drink's stock by [amount] (restocking). Success carries the updated drink. */
    suspend fun addStock(id: Long, amount: Int): SaveResult

    /** Handles one scanned QR value: validates, deducts stock and logs the pickup atomically. */
    suspend fun recordPickup(scannedValue: String): PickupOutcome
}
