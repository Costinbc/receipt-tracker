package com.example.receipttracker.domain.model

object Currencies {

    /** What totals are converted into. One fixed home currency until there is a settings screen. */
    const val HOME = "RON"

    /** Offered on the add form. Any ISO code the rates API knows would work; these are the common ones. */
    val SUPPORTED = listOf(HOME, "EUR", "USD", "GBP")
}
