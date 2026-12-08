package com.example.receipttracker.data.sync

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.work.NetworkType
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.testing.WorkManagerTestInitHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SyncSchedulerTest {

    private lateinit var workManager: WorkManager

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        WorkManagerTestInitHelper.initializeTestWorkManager(context)
        workManager = WorkManager.getInstance(context)
    }

    @Test
    fun schedulePeriodic_twice_keepsOneJobOfEachKindAndWaitsForNetwork() {
        val scheduler = SyncScheduler(workManager, syncEnabled = true)

        scheduler.schedulePeriodic()
        scheduler.schedulePeriodic()

        listOf(SyncScheduler.SYNC_PERIODIC, SyncScheduler.RATES_DAILY).forEach { name ->
            val jobs = workManager.getWorkInfosForUniqueWork(name).get()
            assertEquals(name, 1, jobs.size)
            assertEquals(NetworkType.CONNECTED, jobs.single().constraints.requiredNetworkType)
        }
    }

    @Test
    fun requestSync_repeatedly_leavesOneQueuedRun() {
        val scheduler = SyncScheduler(workManager, syncEnabled = true)

        repeat(3) { scheduler.requestSync() }

        val active = workManager.getWorkInfosForUniqueWork(SyncScheduler.SYNC_NOW).get()
            .filter { it.state == WorkInfo.State.ENQUEUED }
        assertEquals(1, active.size)
    }

    @Test
    fun withoutSupabase_onlyTheRatesJobIsScheduled() {
        val scheduler = SyncScheduler(workManager, syncEnabled = false)

        scheduler.schedulePeriodic()
        scheduler.requestSync()
        scheduler.requestBudgetCheck()

        // The budget is local, so it is checked whether or not there is a server.
        assertEquals(1, workManager.getWorkInfosForUniqueWork(SyncScheduler.BUDGET_CHECK).get().size)
        assertTrue(workManager.getWorkInfosForUniqueWork(SyncScheduler.SYNC_PERIODIC).get().isEmpty())
        assertTrue(workManager.getWorkInfosForUniqueWork(SyncScheduler.SYNC_NOW).get().isEmpty())
        assertEquals(1, workManager.getWorkInfosForUniqueWork(SyncScheduler.RATES_DAILY).get().size)
    }
}
