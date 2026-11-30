package com.lockbox.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.lockbox.app.ble.RealBleLockController
import com.lockbox.app.data.AppStateStore
import com.lockbox.app.ui.LockboxApp

class MainActivity : ComponentActivity() {
    private lateinit var bleController: RealBleLockController
    private lateinit var store: AppStateStore

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        bleController = RealBleLockController(applicationContext)
        store = AppStateStore(applicationContext, bleController)
        setContent {
            LockboxApp(store = store, ble = bleController)
        }
    }
}
