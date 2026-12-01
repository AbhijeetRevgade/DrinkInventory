package com.example.drinkinventory.model

/**
 * Builds and parses the item code stored in the QR code.
 *
 * Format: `HSN:ITEM_ID`, e.g. `22021010:COLA-500`.
 * It is unambiguous because the HSN code is digits only and neither part
 * may contain ':' — so the first ':' always splits the two parts.
 */
object ItemCode {
    const val SEPARATOR = ':'
    const val MAX_ITEM_ID_LENGTH = 32

    private val HSN_REGEX = Regex("^[0-9]{2,8}$")
    private val ITEM_ID_REGEX = Regex("^[A-Za-z0-9_-]{1,$MAX_ITEM_ID_LENGTH}$")

    fun isValidHsn(hsnCode: String): Boolean = HSN_REGEX.matches(hsnCode)

    fun isValidItemId(itemId: String): Boolean = ITEM_ID_REGEX.matches(itemId)

    fun build(hsnCode: String, itemId: String): String = "$hsnCode$SEPARATOR$itemId"

    /** Returns (hsnCode, itemId) when [raw] is a well-formed item code, otherwise null. */
    fun parse(raw: String): Pair<String, String>? {
        val index = raw.indexOf(SEPARATOR)
        if (index < 0) return null
        val hsn = raw.substring(0, index)
        val itemId = raw.substring(index + 1)
        return if (isValidHsn(hsn) && isValidItemId(itemId)) hsn to itemId else null
    }
}
