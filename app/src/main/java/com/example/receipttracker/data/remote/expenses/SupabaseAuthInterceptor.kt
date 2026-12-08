package com.example.receipttracker.data.remote.expenses

import okhttp3.Interceptor
import okhttp3.Response

/**
 * Supabase wants the project key twice: as `apikey` to reach the project, and as a bearer token
 * that row-level security evaluates. The anon key is meant to ship inside apps, so what protects
 * the data is the policies in `supabase/schema.sql`, not the key being secret.
 */
class SupabaseAuthInterceptor(private val anonKey: String) : Interceptor {

    override fun intercept(chain: Interceptor.Chain): Response =
        chain.proceed(
            chain.request().newBuilder()
                .header("apikey", anonKey)
                .header("Authorization", "Bearer $anonKey")
                .build()
        )
}
