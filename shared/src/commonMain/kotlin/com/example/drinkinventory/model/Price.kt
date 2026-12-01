package com.example.drinkinventory.model

/** Converts between user-entered prices ("25.5") and minor units (2550 paise). */
object Price {
    // Up to 9 whole digits and up to 2 decimals. No minus sign, so it can't be negative.
    private val PRICE_REGEX = Regex("^[0-9]{1,9}(\\.[0-9]{1,2})?$")

    /** Returns the price in minor units, or null if [text] is not a valid non-negative amount. */
    fun parseToMinor(text: String): Long? {
        val value = text.trim()
        if (!PRICE_REGEX.matches(value)) return null
        val whole = value.substringBefore('.').toLong()
        val fraction = value.substringAfter('.', "").padEnd(2, '0').toLong()
        return whole * 100 + fraction
    }

    /** 2550 -> "25.50" */
    fun format(minor: Long): String {
        val whole = minor / 100
        val fraction = (minor % 100).toString().padStart(2, '0')
        return "$whole.$fraction"
    }
}
