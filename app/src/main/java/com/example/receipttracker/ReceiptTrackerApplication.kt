package com.example.receipttracker

import android.app.Application
import com.example.receipttracker.di.ServiceLocator

/**
 * Exists only to hand the application Context to [ServiceLocator] before any screen asks it for a
 * repository. Opening the database here, once, also keeps it off the first screen's critical path.
 */
class ReceiptTrackerApplication : Application() {

    override fun onCreate() {
        super.onCreate()
        ServiceLocator.initialise(this)
    }
}
