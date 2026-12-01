package com.example.drinkinventory.data.remote

import com.example.drinkinventory.model.Drink
import com.example.drinkinventory.model.Pickup

/**
 * Seam for a future backend API. Not used in the demo (everything is local).
 *
 * To add an API later:
 *  1. Implement this interface (e.g. with Ktor) in this package.
 *  2. Create a repository (e.g. SyncingDrinkRepository) that writes to Room first
 *     and then syncs through this data source.
 *  3. Swap the repository in AppContainer. Screens and ViewModels stay unchanged
 *     because they only depend on the DrinkRepository interface.
 */
interface DrinkRemoteDataSource {
    suspend fun fetchDrinks(): List<Drink>
    suspend fun upsertDrink(drink: Drink)
    suspend fun deleteDrink(itemId: String)
    suspend fun uploadPickup(pickup: Pickup)
}
