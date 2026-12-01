package com.example.drinkinventory.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.example.drinkinventory.model.PickupOutcome
import kotlinx.coroutines.flow.Flow

@Dao
abstract class InventoryDao {

    // ---------- Drinks ----------

    @Query("SELECT * FROM drinks ORDER BY name COLLATE NOCASE, id")
    abstract fun observeDrinks(): Flow<List<DrinkEntity>>

    @Query("SELECT * FROM drinks WHERE id = :id")
    abstract suspend fun getDrinkById(id: Long): DrinkEntity?

    @Query("SELECT * FROM drinks WHERE item_id = :itemId LIMIT 1")
    abstract suspend fun getDrinkByItemId(itemId: String): DrinkEntity?

    @Query("SELECT * FROM drinks WHERE item_code = :itemCode LIMIT 1")
    abstract suspend fun getDrinkByItemCode(itemCode: String): DrinkEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    abstract suspend fun insertDrink(drink: DrinkEntity): Long

    @Update(onConflict = OnConflictStrategy.ABORT)
    abstract suspend fun updateDrink(drink: DrinkEntity): Int

    @Query("DELETE FROM drinks WHERE id = :id")
    abstract suspend fun deleteDrink(id: Long): Int

    /** Returns 1 if a unit was deducted, 0 if stock was already 0. Never goes negative. */
    @Query("UPDATE drinks SET quantity = quantity - 1 WHERE id = :id AND quantity > 0")
    abstract suspend fun decrementStock(id: Long): Int

    /**
     * Adds [amount] units in one atomic statement. Returns 1 on success, 0 if the drink
     * no longer exists or the new total would go above [maxQuantity].
     */
    @Query("UPDATE drinks SET quantity = quantity + :amount WHERE id = :id AND quantity + :amount <= :maxQuantity")
    abstract suspend fun increaseStock(id: Long, amount: Int, maxQuantity: Int): Int

    // ---------- Pickups ----------

    @Insert
    abstract suspend fun insertPickup(pickup: PickupEntity): Long

    @Query("SELECT * FROM pickups ORDER BY picked_up_at DESC, id DESC")
    abstract fun observePickups(): Flow<List<PickupEntity>>

    /**
     * Deducts one unit AND saves the pickup record in ONE transaction.
     * If anything throws, Room rolls back both writes, so stock and history
     * can never disagree.
     */
    @Transaction
    open suspend fun recordPickup(itemCode: String, scannedAt: Long): PickupOutcome {
        val drink = getDrinkByItemCode(itemCode) ?: return PickupOutcome.UnknownItem(itemCode)
        if (decrementStock(drink.id) != 1) return PickupOutcome.OutOfStock(drink.name)

        insertPickup(
            PickupEntity(
                drinkId = drink.id,
                drinkName = drink.name,
                itemId = drink.itemId,
                itemCode = drink.itemCode,
                quantity = 1,
                pickedUpAt = scannedAt,
            ),
        )
        return PickupOutcome.Success(
            drinkName = drink.name,
            itemId = drink.itemId,
            remainingStock = drink.quantity - 1,
        )
    }
}
