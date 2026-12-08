package com.example.receipttracker.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MoneyTest {

    @Test
    fun `reads a plain amount`() {
        assertEquals(18745L, parseTotalMinor("187.45"))
    }

    @Test
    fun `accepts a comma, because a Romanian keyboard offers one`() {
        assertEquals(18745L, parseTotalMinor("187,45"))
    }

    @Test
    fun `does not lose a cent to floating point`() {
        // "19.99".toDouble() * 100 is 1998.9999999999998, which rounds the wrong way when truncated.
        assertEquals(1999L, parseTotalMinor("19.99"))
    }

    @Test
    fun `rounds anything longer than two decimals`() {
        assertEquals(1235L, parseTotalMinor("12.345"))
    }

    @Test
    fun `rejects what is not a usable amount`() {
        assertNull(parseTotalMinor(""))
        assertNull(parseTotalMinor("   "))
        assertNull(parseTotalMinor("abc"))
        assertNull(parseTotalMinor("0"))
        assertNull(parseTotalMinor("-5"))
    }
}
