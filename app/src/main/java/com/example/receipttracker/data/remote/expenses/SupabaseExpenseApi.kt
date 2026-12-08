package com.example.receipttracker.data.remote.expenses

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Headers
import retrofit2.http.POST
import retrofit2.http.Query
import java.time.Instant

/**
 * The `expenses` table on Supabase, through its PostgREST endpoint. Table and policies are in
 * `supabase/schema.sql`. Nothing calls this yet; the sync worker uses it in the next PR.
 */
interface SupabaseExpenseApi {

    /**
     * Insert or update by `id`. The id is a UUID made on the phone, so a row created offline has
     * its final key before the server ever sees it, and sending it twice after a retry updates the
     * same row instead of creating a duplicate.
     */
    @Headers("Prefer: resolution=merge-duplicates,return=minimal")
    @POST("rest/v1/expenses")
    suspend fun upsert(@Body rows: List<ExpenseDto>)

    /** [updatedAt] and [order] use PostgREST's syntax; call [changedSince] instead. */
    @GET("rest/v1/expenses")
    suspend fun list(
        @Query("updated_at") updatedAt: String,
        @Query("order") order: String,
    ): List<ExpenseDto>
}

/**
 * Rows the server changed after [since], oldest first, so the caller can remember the last
 * `updated_at` it processed and continue from there next time.
 */
suspend fun SupabaseExpenseApi.changedSince(since: Instant): List<ExpenseDto> =
    list(updatedAt = "gt.$since", order = "updated_at.asc")

/**
 * One row as the server stores it. Amounts stay in minor units, as everywhere else in the app.
 *
 * [updatedAt] is null when sending: the server stamps it, so the order of changes never depends on
 * how wrong a phone's clock is. [deleted] is a tombstone, so a delete made on one phone can reach
 * the others instead of the row just disappearing from one of them.
 */
@Serializable
data class ExpenseDto(
    val id: String,
    val merchant: String,
    @SerialName("total_minor") val totalMinor: Long,
    val currency: String,
    val date: String,
    val category: String,
    val note: String = "",
    val deleted: Boolean = false,
    @SerialName("updated_at") val updatedAt: String? = null,
)
