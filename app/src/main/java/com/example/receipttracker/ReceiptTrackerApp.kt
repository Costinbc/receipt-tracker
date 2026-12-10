package com.example.receipttracker

import android.app.Application
import com.example.receipttracker.di.ServiceLocator

/**
 * Runs once per process, before any screen. Background work is scheduled here rather than in
 * MainActivity.onCreate, which also runs on every rotation and every activity recreation.
 */
class ReceiptTrackerApp : Application() {
    override fun onCreate() {
        super.onCreate()
        ServiceLocator.syncScheduler(this).schedulePeriodic()
    }
}
