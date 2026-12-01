package com.example.drinkinventory.data.repository

import com.example.drinkinventory.data.local.DrinkEntity
import com.example.drinkinventory.data.local.InventoryDao
import com.example.drinkinventory.data.local.toModel
import com.example.drinkinventory.model.Drink
import com.example.drinkinventory.model.DrinkInput
import com.example.drinkinventory.model.DrinkValidator
import com.example.drinkinventory.model.ItemCode
import com.example.drinkinventory.model.Pickup
import com.example.drinkinventory.model.PickupOutcome
import com.example.drinkinventory.model.SaveResult
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlin.coroutines.cancellation.CancellationException

/**
 * Room-backed repository.
 * @param clock returns "now" in epoch millis. Injected so tests can control time
 *              and so common code doesn't depend on a platform clock.
 */
class LocalDrinkRepository(
    private val dao: InventoryDao,
    private val clock: () -> Long,
) : DrinkRepository {

    override fun observeDrinks(): Flow<List<Drink>> =
        dao.observeDrinks().map { list -> list.map { it.toModel() } }

    override fun observePickups(): Flow<List<Pickup>> =
        dao.observePickups().map { list -> list.map { it.toModel() } }

    override suspend fun getDrink(id: Long): Drink? = dao.getDrinkById(id)?.toModel()

    override suspend fun addDrink(input: DrinkInput): SaveResult {
        // Friendly check first; the UNIQUE index below is the real guarantee.
        if (dao.getDrinkByItemId(input.itemId) != null) return SaveResult.DuplicateItemId(input.itemId)

        return try {
            val entity = DrinkEntity(
                name = input.name,
                itemId = input.itemId,
                priceMinor = input.priceMinor,
                hsnCode = input.hsnCode,
                itemCode = input.itemCode,
                quantity = input.quantity,
                createdAt = clock(), // set automatically on save
            )
            val newId = dao.insertDrink(entity)
            SaveResult.Success(entity.copy(id = newId).toModel())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (dao.getDrinkByItemId(input.itemId) != null) {
                SaveResult.DuplicateItemId(input.itemId)
            } else {
                SaveResult.Failure("Could not save the drink: ${e.message ?: "database error"}")
            }
        }
    }

    override suspend fun updateDrink(id: Long, input: DrinkInput): SaveResult {
        val existing = dao.getDrinkById(id) ?: return SaveResult.NotFound

        val sameItemId = dao.getDrinkByItemId(input.itemId)
        if (sameItemId != null && sameItemId.id != id) return SaveResult.DuplicateItemId(input.itemId)

        return try {
            val updated = existing.copy(
                name = input.name,
                itemId = input.itemId,
                priceMinor = input.priceMinor,
                hsnCode = input.hsnCode,
                // Re-derived on every save, so if HSN or Item ID changed, the QR changes too.
                itemCode = input.itemCode,
                quantity = input.quantity,
                // createdAt is kept from the original record.
            )
            if (dao.updateDrink(updated) == 1) SaveResult.Success(updated.toModel()) else SaveResult.NotFound
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            SaveResult.Failure("Could not update the drink: ${e.message ?: "database error"}")
        }
    }

    override suspend fun deleteDrink(id: Long): Boolean = try {
        dao.deleteDrink(id) == 1
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        false
    }

    override suspend fun addStock(id: Long, amount: Int): SaveResult {
        if (amount < 1) return SaveResult.Failure("Add at least 1 unit")
        return try {
            val changed = dao.increaseStock(id, amount, DrinkValidator.MAX_QUANTITY)
            val drink = dao.getDrinkById(id) ?: return SaveResult.NotFound
            if (changed == 1) {
                SaveResult.Success(drink.toModel())
            } else {
                SaveResult.Failure("Stock can't go above ${DrinkValidator.MAX_QUANTITY}")
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            SaveResult.Failure("Could not add stock: ${e.message ?: "database error"}")
        }
    }

    override suspend fun recordPickup(scannedValue: String): PickupOutcome {
        val code = scannedValue.trim()
        if (ItemCode.parse(code) == null) return PickupOutcome.InvalidCode(scannedValue)

        return try {
            dao.recordPickup(itemCode = code, scannedAt = clock())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // The transaction was rolled back: stock and history are unchanged.
            PickupOutcome.Failure("Could not save the pickup: ${e.message ?: "database error"}")
        }
    }
}
