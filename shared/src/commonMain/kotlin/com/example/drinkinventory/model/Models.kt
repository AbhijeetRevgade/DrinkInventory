package com.example.drinkinventory.model

/** A drink in the inventory (what the UI works with — not the Room entity). */
data class Drink(
    val id: Long,
    val name: String,
    val itemId: String,
    /** Price in minor units (paise) to avoid floating-point rounding errors. */
    val priceMinor: Long,
    /** Kept as text so leading zeros (e.g. "0402") are never lost. */
    val hsnCode: String,
    /** Value encoded in the QR code, always "HSN:ITEM_ID". */
    val itemCode: String,
    val quantity: Int,
    val createdAt: Long,
)

/**
 * One successful pickup. Drink details are copied (snapshotted) at scan time,
 * so history stays readable even after the drink is edited or deleted.
 */
data class Pickup(
    val id: Long,
    val drinkId: Long?,
    val drinkName: String,
    val itemId: String,
    val itemCode: String,
    val quantity: Int,
    val pickedUpAt: Long,
)

/** Already-validated values used to create or update a drink. */
data class DrinkInput(
    val name: String,
    val itemId: String,
    val priceMinor: Long,
    val hsnCode: String,
    val quantity: Int,
) {
    val itemCode: String get() = ItemCode.build(hsnCode, itemId)
}

/** Result of saving (adding or editing) a drink. */
sealed interface SaveResult {
    data class Success(val drink: Drink) : SaveResult
    data class DuplicateItemId(val itemId: String) : SaveResult
    data object NotFound : SaveResult
    data class Failure(val message: String) : SaveResult
}

/** Result of scanning a QR code to pick up a drink. */
sealed interface PickupOutcome {
    data class Success(
        val drinkName: String,
        val itemId: String,
        val remainingStock: Int,
    ) : PickupOutcome

    /** The QR code is not in the HSN:ITEM_ID format. */
    data class InvalidCode(val rawValue: String) : PickupOutcome

    /** Format is fine but no drink has this item code. */
    data class UnknownItem(val itemCode: String) : PickupOutcome

    data class OutOfStock(val drinkName: String) : PickupOutcome

    /** Database write failed; the transaction was rolled back. */
    data class Failure(val message: String) : PickupOutcome
}
