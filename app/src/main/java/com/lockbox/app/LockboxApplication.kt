package com.lockbox.app

import android.app.Application
import com.lockbox.app.ble.RealBleLockController
import com.lockbox.app.data.AppStateStore

class LockboxApplication : Application() {
    lateinit var bleController: RealBleLockController
        private set
    lateinit var store: AppStateStore
        private set

    override fun onCreate() {
        super.onCreate()
        bleController = RealBleLockController(applicationContext)
        store = AppStateStore(applicationContext, bleController)
    }
}
