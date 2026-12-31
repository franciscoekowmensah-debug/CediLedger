package com.example

import android.app.Application
import com.example.sms.BudgetAlertNotifier

class CediLedgerApp : Application() {
    override fun onCreate() {
        super.onCreate()
        BudgetAlertNotifier.ensureChannel(this)
    }
}
