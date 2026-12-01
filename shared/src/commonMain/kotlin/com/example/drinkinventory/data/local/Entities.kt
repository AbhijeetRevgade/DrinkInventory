package com.example.drinkinventory.data.local

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/** "drinks" table. Item ID is unique (case-insensitive) and so is the derived item code. */
@Entity(
    tableName = "drinks",
    indices = [
        Index(value = ["item_id"], unique = true),
        Index(value = ["item_code"], unique = true),
    ],
)
data class DrinkEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    @ColumnInfo(name = "item_id", collate = ColumnInfo.NOCASE) val itemId: String,
    @ColumnInfo(name = "price_minor") val priceMinor: Long,
    @ColumnInfo(name = "hsn_code") val hsnCode: String,
    @ColumnInfo(name = "item_code") val itemCode: String,
    val quantity: Int,
    @ColumnInfo(name = "created_at") val createdAt: Long,
)

/**
 * "pickups" table. There is deliberately NO foreign key to drinks: the drink
 * details are copied here, so deleting or editing a drink never breaks history.
 */
@Entity(
    tableName = "pickups",
    indices = [Index(value = ["picked_up_at"])],
)
data class PickupEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "drink_id") val drinkId: Long?,
    @ColumnInfo(name = "drink_name") val drinkName: String,
    @ColumnInfo(name = "item_id") val itemId: String,
    @ColumnInfo(name = "item_code") val itemCode: String,
    val quantity: Int,
    @ColumnInfo(name = "picked_up_at") val pickedUpAt: Long,
)
