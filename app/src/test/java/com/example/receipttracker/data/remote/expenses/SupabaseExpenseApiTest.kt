package com.example.receipttracker.data.remote.expenses

import com.example.receipttracker.di.ServiceLocator
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonArray
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Before
import org.junit.Test
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import java.time.Instant

class SupabaseExpenseApiTest {

    private val server = MockWebServer()
    private lateinit var api: SupabaseExpenseApi

    @Before
    fun setUp() {
        server.start()
        val client = OkHttpClient.Builder().addInterceptor(SupabaseAuthInterceptor("anon-key")).build()
        api = Retrofit.Builder()
            .baseUrl(server.url("/"))
            .client(client)
            .addConverterFactory(ServiceLocator.json.asConverterFactory("application/json".toMediaType()))
            .build()
            .create(SupabaseExpenseApi::class.java)
    }

    @After
    fun tearDown() = server.close()

    private val dto = ExpenseDto(
        id = "7f1c7e5e-3b8f-4d43-9a57-1c2a9f0b6d11",
        merchant = "Lidl",
        totalMinor = 4_250,
        currency = "RON",
        date = "2026-03-09",
        category = "GROCERIES",
    )

    @Test
    fun `upsert sends the key twice and asks the server to merge on id`() = runTest {
        server.enqueue(MockResponse.Builder().code(201).build())

        api.upsert(listOf(dto))

        val request = server.takeRequest()
        assertEquals("POST", request.method)
        assertEquals("/rest/v1/expenses", request.target)
        assertEquals("anon-key", request.headers["apikey"])
        assertEquals("Bearer anon-key", request.headers["Authorization"])
        assertEquals("resolution=merge-duplicates,return=minimal", request.headers["Prefer"])

        val row = Json.parseToJsonElement(request.body!!.utf8()).jsonArray.single().jsonObject
        assertEquals("4250", row["total_minor"].toString())
        // Left for the server to stamp, so a wrong phone clock cannot reorder changes.
        assertFalse("updated_at" in row)
    }

    @Test
    fun `every row of a batch has the same keys, defaults included`() = runTest {
        server.enqueue(MockResponse.Builder().code(201).build())

        // One row at the defaults (no note, not deleted), one that is not.
        api.upsert(listOf(dto, dto.copy(id = "second", note = "Dinner", deleted = true)))

        val rows = Json.parseToJsonElement(server.takeRequest().body!!.utf8()).jsonArray.map { it.jsonObject }
        // PostgREST needs matching keys in a bulk upsert; a missing "note" would also leave a
        // cleared note unchanged on the server.
        assertEquals(rows[0].keys, rows[1].keys)
        assertEquals("\"\"", rows[0]["note"].toString())
        assertEquals("false", rows[0]["deleted"].toString())
        assertFalse(rows.any { "updated_at" in it })
    }

    @Test
    fun `changedSince asks for newer rows, oldest first, and reads them back`() = runTest {
        server.enqueue(
            MockResponse.Builder()
                .body(
                    """[{"id":"${dto.id}","merchant":"Lidl","total_minor":4250,"currency":"RON",
                    "date":"2026-03-09","category":"GROCERIES","note":"","deleted":true,
                    "updated_at":"2026-03-09T10:00:00.123+00:00","extra_column":1}]"""
                )
                .build()
        )

        val rows = api.changedSince(Instant.parse("2026-03-01T00:00:00Z"))

        val url = server.takeRequest().url
        assertEquals("gt.2026-03-01T00:00:00Z", url.queryParameter("updated_at"))
        assertEquals("updated_at.asc", url.queryParameter("order"))
        assertEquals(dto.copy(deleted = true, updatedAt = "2026-03-09T10:00:00.123+00:00"), rows.single())
    }
}
