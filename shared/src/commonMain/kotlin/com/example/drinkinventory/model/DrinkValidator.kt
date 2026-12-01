package com.example.drinkinventory.model

enum class DrinkField { NAME, ITEM_ID, PRICE, HSN_CODE, QUANTITY }

/** Raw text exactly as typed in the form. */
data class DrinkFormValues(
    val name: String,
    val itemId: String,
    val price: String,
    val hsnCode: String,
    val quantity: String,
)

sealed interface ValidationResult {
    data class Valid(val input: DrinkInput) : ValidationResult

    /** Errors are kept in form order, so the first one is the top-most field. */
    data class Invalid(val errors: Map<DrinkField, String>) : ValidationResult
}

/** Result of checking the "Add stock" amount typed by the user. */
sealed interface StockAmountResult {
    data class Valid(val amount: Int) : StockAmountResult
    data class Invalid(val message: String) : StockAmountResult
}

/** Pure validation logic — no Android or database code, so it is easy to unit test. */
object DrinkValidator {

    /** Checks how many units to add: a whole number of at least 1, and the new total stays within the limit. */
    fun validateStockToAdd(text: String, currentQuantity: Int): StockAmountResult {
        val value = text.trim()
        if (value.isEmpty()) return StockAmountResult.Invalid("Enter how many units to add")
        val amount = value.takeIf { QUANTITY_REGEX.matches(it) }?.toInt()
            ?: return StockAmountResult.Invalid("Enter a whole number, e.g. 5")
        if (amount < 1) return StockAmountResult.Invalid("Add at least 1 unit")
        val room = MAX_QUANTITY - currentQuantity
        if (amount > room) return StockAmountResult.Invalid("You can add at most $room (limit $MAX_QUANTITY)")
        return StockAmountResult.Valid(amount)
    }

    const val MAX_NAME_LENGTH = 60
    const val MAX_QUANTITY = 1_000_000
    private val QUANTITY_REGEX = Regex("^[0-9]{1,7}$")

    fun validate(values: DrinkFormValues): ValidationResult {
        val errors = linkedMapOf<DrinkField, String>()

        val name = values.name.trim()
        when {
            name.isEmpty() -> errors[DrinkField.NAME] = "Drink name is required"
            name.length > MAX_NAME_LENGTH ->
                errors[DrinkField.NAME] = "Drink name must be at most $MAX_NAME_LENGTH characters"
        }

        val itemId = values.itemId.trim()
        when {
            itemId.isEmpty() -> errors[DrinkField.ITEM_ID] = "Item ID is required"
            !ItemCode.isValidItemId(itemId) -> errors[DrinkField.ITEM_ID] =
                "Item ID can only use letters, numbers, '-' and '_' (max ${ItemCode.MAX_ITEM_ID_LENGTH})"
        }

        val priceText = values.price.trim()
        val priceMinor = Price.parseToMinor(priceText)
        when {
            priceText.isEmpty() -> errors[DrinkField.PRICE] = "Price is required"
            priceMinor == null -> errors[DrinkField.PRICE] =
                "Price must be a valid non-negative amount, e.g. 25 or 25.50"
        }

        val hsnCode = values.hsnCode.trim()
        when {
            hsnCode.isEmpty() -> errors[DrinkField.HSN_CODE] = "HSN code is required"
            !ItemCode.isValidHsn(hsnCode) -> errors[DrinkField.HSN_CODE] = "HSN code must be 2 to 8 digits"
        }

        val quantityText = values.quantity.trim()
        val quantity = quantityText.takeIf { QUANTITY_REGEX.matches(it) }?.toInt()
        when {
            quantityText.isEmpty() -> errors[DrinkField.QUANTITY] = "Quantity is required"
            quantity == null || quantity > MAX_QUANTITY -> errors[DrinkField.QUANTITY] =
                "Quantity must be a whole number from 0 to $MAX_QUANTITY"
        }

        if (errors.isNotEmpty()) return ValidationResult.Invalid(errors)

        return ValidationResult.Valid(
            DrinkInput(
                name = name,
                itemId = itemId,
                priceMinor = priceMinor!!,
                hsnCode = hsnCode,
                quantity = quantity!!,
            ),
        )
    }
}
