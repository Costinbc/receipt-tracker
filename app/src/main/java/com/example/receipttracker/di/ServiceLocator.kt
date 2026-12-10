package com.example.receipttracker.di

import android.content.Context
import androidx.datastore.preferences.preferencesDataStore
import androidx.work.WorkManager
import com.example.receipttracker.BuildConfig
import com.example.receipttracker.budget.AndroidBudgetNotifier
import com.example.receipttracker.budget.BudgetAlertChecker
import com.example.receipttracker.data.local.AppDatabase
import com.example.receipttracker.data.remote.expenses.SupabaseAuthInterceptor
import com.example.receipttracker.data.remote.expenses.SupabaseExpenseApi
import com.example.receipttracker.data.remote.rates.FrankfurterApi
import com.example.receipttracker.data.repository.DataStoreBudgetRepository
import com.example.receipttracker.data.repository.PermissionHistory
import com.example.receipttracker.data.repository.DefaultExchangeRateRepository
import com.example.receipttracker.data.repository.RoomExpenseRepository
import com.example.receipttracker.data.sync.DataStoreSyncCursorStore
import com.example.receipttracker.data.sync.ExpenseSyncer
import com.example.receipttracker.data.sync.SyncScheduler
import com.example.receipttracker.data.sync.WorkManagerSyncController
import com.example.receipttracker.domain.model.Currencies
import com.example.receipttracker.domain.repository.BudgetRepository
import com.example.receipttracker.domain.repository.ExchangeRateRepository
import com.example.receipttracker.domain.repository.ExpenseRepository
import com.example.receipttracker.domain.repository.SyncController
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import java.util.concurrent.TimeUnit

/** One file for small settings (sync cursor, budget). DataStore requires a single instance per file. */
private val Context.settingsDataStore by preferencesDataStore(name = "settings")

/**
 * One place that decides which implementations the app runs with.
 *
 * This is a stand-in for a real dependency injection container, which arrives with Hilt later.
 * The ViewModels only ever see the repository interfaces, so swapping what is behind them touches
 * this file and nothing else.
 *
 * Everything is created on first use from a Context. There is no separate "initialise first"
 * step, so there is no order in which callers can get it wrong.
 */
object ServiceLocator {

    @Volatile
    private var database: AppDatabase? = null

    @Volatile
    private var expenseRepository: ExpenseRepository? = null

    @Volatile
    private var exchangeRateRepository: ExchangeRateRepository? = null

    /** Shared by every API: one connection pool and one set of timeouts for the whole app. */
    private val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            // Short enough that a dead connection fails fast and the app falls back to its cache.
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .build()
    }

    /**
     * ignoreUnknownKeys: the API adding a field does not break the app.
     *
     * encodeDefaults: every row of an upload carries every field. By default kotlinx leaves out
     * fields still at their default value, so a row without a note had no "note" key while the
     * next row had one. PostgREST requires all objects of a bulk upsert to have the same keys, and
     * a missing key would also mean a cleared note never reaches the server.
     *
     * explicitNulls = false: null fields are still left out, so `updated_at` is never sent and the
     * server always stamps it.
     */
    internal val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        explicitNulls = false
    }

    fun expenseRepository(context: Context): ExpenseRepository =
        expenseRepository ?: synchronized(this) {
            expenseRepository ?: RoomExpenseRepository(
                dao = database(context).expenseDao(),
                // The application context: this lambda lives as long as the app, an Activity must not.
                onLocalChange = {
                    syncScheduler(context.applicationContext).run {
                        requestSync()
                        requestBudgetCheck()
                    }
                },
            ).also { expenseRepository = it }
        }

    fun exchangeRateRepository(context: Context): ExchangeRateRepository =
        exchangeRateRepository ?: synchronized(this) {
            exchangeRateRepository ?: DefaultExchangeRateRepository(
                api = retrofit(FrankfurterApi.BASE_URL).create(FrankfurterApi::class.java),
                dao = database(context).exchangeRateDao(),
                base = Currencies.HOME,
            ).also { exchangeRateRepository = it }
        }

    /**
     * Null when no Supabase project is configured (the keys come from local.properties, which is
     * not in git). The app is fully usable without it: sync simply has nowhere to go.
     */
    val supabaseExpenseApi: SupabaseExpenseApi? by lazy {
        val url = BuildConfig.SUPABASE_URL
        if (url.isBlank()) return@lazy null
        // Its own client built from the shared one: the key must not ride along to other APIs.
        val client = httpClient.newBuilder()
            .addInterceptor(SupabaseAuthInterceptor(BuildConfig.SUPABASE_ANON_KEY))
            .build()
        retrofit(url.trimEnd('/') + "/", client).create(SupabaseExpenseApi::class.java)
    }

    /** Null when Supabase is not configured, in which case the app is simply local-only. */
    fun expenseSyncer(context: Context): ExpenseSyncer? {
        val api = supabaseExpenseApi ?: return null
        return ExpenseSyncer(
            dao = database(context).expenseDao(),
            api = api,
            cursor = DataStoreSyncCursorStore(context.applicationContext.settingsDataStore),
        )
    }

    fun budgetRepository(context: Context): BudgetRepository =
        DataStoreBudgetRepository(context.applicationContext.settingsDataStore)

    fun permissionHistory(context: Context): PermissionHistory =
        PermissionHistory(context.applicationContext.settingsDataStore)

    fun budgetAlertChecker(context: Context): BudgetAlertChecker = BudgetAlertChecker(
        expenses = expenseRepository(context),
        rates = exchangeRateRepository(context),
        budget = budgetRepository(context),
        notifier = AndroidBudgetNotifier(context.applicationContext),
    )

    fun syncScheduler(context: Context): SyncScheduler =
        SyncScheduler(WorkManager.getInstance(context.applicationContext), syncEnabled = supabaseExpenseApi != null)

    fun syncController(context: Context): SyncController = WorkManagerSyncController(
        workManager = WorkManager.getInstance(context.applicationContext),
        scheduler = syncScheduler(context),
        isEnabled = supabaseExpenseApi != null,
    )

    // Checked again inside the lock: two screens asking at once must not open two databases.
    private fun database(context: Context): AppDatabase =
        database ?: synchronized(this) {
            database ?: AppDatabase.build(context).also { database = it }
        }

    private fun retrofit(baseUrl: String, client: OkHttpClient = httpClient): Retrofit = Retrofit.Builder()
        .baseUrl(baseUrl)
        .client(client)
        .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
        .build()
}
