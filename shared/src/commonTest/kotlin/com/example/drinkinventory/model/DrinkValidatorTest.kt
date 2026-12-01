package com.example.drinkinventory.model

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

class DrinkValidatorTest {

    private fun values(
        name: String = "Cola",
        itemId: String = "COLA-500",
        price: String = "40.50",
        hsn: String = "0402",
        qty: String = "2",
    ) = DrinkFormValues(name, itemId, price, hsn, qty)

    @Test
    fun validFormProducesInputWithItemCode() {
        val result = assertIs<ValidationResult.Valid>(DrinkValidator.validate(values()))
        assertEquals(4050, result.input.priceMinor)
        assertEquals("0402", result.input.hsnCode) // leading zero kept
        assertEquals("0402:COLA-500", result.input.itemCode)
        assertEquals(2, result.input.quantity)
    }

    @Test
    fun missingFieldsAreReported() {
        val result = assertIs<ValidationResult.Invalid>(
            DrinkValidator.validate(DrinkFormValues("", " ", "", "", "")),
        )
        assertEquals(DrinkField.entries.toSet(), result.errors.keys)
    }

    @Test
    fun negativeOrMalformedPriceIsRejected() {
        listOf("-1", "abc", "1.234", "1,50", ".5").forEach {
            val result = assertIs<ValidationResult.Invalid>(DrinkValidator.validate(values(price = it)))
            assertTrue(DrinkField.PRICE in result.errors, "price '$it' should be invalid")
        }
    }

    @Test
    fun zeroPriceAndZeroQuantityAreAllowed() {
        assertIs<ValidationResult.Valid>(DrinkValidator.validate(values(price = "0", qty = "0")))
    }

    @Test
    fun nonWholeOrNegativeQuantityIsRejected() {
        listOf("-1", "1.5", "two").forEach {
            val result = assertIs<ValidationResult.Invalid>(DrinkValidator.validate(values(qty = it)))
            assertTrue(DrinkField.QUANTITY in result.errors)
        }
    }

    @Test
    fun itemIdWithSeparatorIsRejected() {
        val result = assertIs<ValidationResult.Invalid>(DrinkValidator.validate(values(itemId = "A:B")))
        assertTrue(DrinkField.ITEM_ID in result.errors)
    }

    @Test
    fun itemCodeParsing() {
        assertEquals("0402" to "COLA-500", ItemCode.parse("0402:COLA-500"))
        assertNull(ItemCode.parse("hello world"))
        assertNull(ItemCode.parse("04A2:COLA"))
        assertNull(ItemCode.parse("0402:"))
        assertNull(ItemCode.parse("0402:A:B"))
    }

    @Test
    fun stockToAddValidation() {
        assertEquals(StockAmountResult.Valid(5), DrinkValidator.validateStockToAdd(" 5 ", currentQuantity = 2))
        listOf("", "0", "-3", "1.5", "abc").forEach {
            assertIs<StockAmountResult.Invalid>(DrinkValidator.validateStockToAdd(it, currentQuantity = 2), "'$it'")
        }
        // Would go above the 1,000,000 limit
        assertIs<StockAmountResult.Invalid>(DrinkValidator.validateStockToAdd("2", DrinkValidator.MAX_QUANTITY - 1))
    }

    @Test
    fun priceFormatting() {
        assertEquals("40.50", Price.format(4050))
        assertEquals("0.05", Price.format(5))
    }
}
