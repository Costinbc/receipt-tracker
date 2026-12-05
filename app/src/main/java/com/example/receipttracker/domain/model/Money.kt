package com.example.receipttracker.domain.model

import java.math.RoundingMode

/**
 * Turns what the user typed into minor units, or null if it is not a usable amount.
 *
 * It goes through [java.math.BigDecimal] rather than [Double] on purpose: "19.99".toDouble() * 100
 * is 1998.9999999999998, and rounding that is a guess we do not have to make. Both separators are
 * accepted because a Romanian keyboard offers a comma and the app must not argue with it.
 */
fun parseTotalMinor(input: String): Long? {
    val value = input.trim().replace(',', '.').toBigDecimalOrNull() ?: return null
    if (value.signum() <= 0) return null
    return value.setScale(2, RoundingMode.HALF_UP).movePointRight(2).toLong()
}
