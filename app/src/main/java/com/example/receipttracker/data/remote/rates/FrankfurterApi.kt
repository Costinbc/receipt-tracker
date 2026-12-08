package com.example.receipttracker.data.remote.rates

import kotlinx.serialization.Serializable
import retrofit2.http.GET
import retrofit2.http.Query

/**
 * Frankfurter: free, no API key, European Central Bank reference rates, published once per
 * working day. https://frankfurter.dev
 */
interface FrankfurterApi {

    @GET("v1/latest")
    suspend fun latest(@Query("base") base: String): LatestRatesDto

    companion object {
        const val BASE_URL = "https://api.frankfurter.dev/"
    }
}

/**
 * The wire format, kept separate from the domain [com.example.receipttracker.domain.model.ExchangeRates]
 * so a change in the API's JSON stops here. Rates arrive as JSON numbers; they are read as [Double]
 * only because that is what a JSON number is, and are turned into exact decimals via their string
 * form straight away.
 */
@Serializable
data class LatestRatesDto(
    val base: String,
    val date: String,
    val rates: Map<String, Double>,
)
