package com.example.receipttracker.data.remote.rates

import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import okhttp3.MediaType.Companion.toMediaType
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory

/** Runs the real Retrofit + serialization stack against a local fake server. */
class FrankfurterApiTest {

    private val server = MockWebServer()
    private lateinit var api: FrankfurterApi

    @Before
    fun setUp() {
        server.start()
        api = Retrofit.Builder()
            .baseUrl(server.url("/"))
            .addConverterFactory(Json { ignoreUnknownKeys = true }.asConverterFactory("application/json".toMediaType()))
            .build()
            .create(FrankfurterApi::class.java)
    }

    @After
    fun tearDown() = server.close()

    @Test
    fun `asks for the latest rates against the given base and parses the answer`() = runTest {
        // A trimmed copy of a real response, including the "amount" field we don't model.
        server.enqueue(
            MockResponse.Builder()
                .body("""{"amount":1.0,"base":"RON","date":"2026-12-08","rates":{"EUR":0.18691,"USD":0.2178}}""")
                .build(),
        )

        val response = api.latest("RON")

        val request = server.takeRequest()
        assertEquals("/v1/latest?base=RON", request.target)
        assertEquals("RON", response.base)
        assertEquals("2026-12-08", response.date)
        assertEquals(mapOf("EUR" to 0.18691, "USD" to 0.2178), response.rates)
    }
}
