package com.lockbox.app

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.lockbox.app.ble.RealBleLockController
import com.lockbox.app.data.AppStateStore
import com.lockbox.app.ui.LockboxApp

class MainActivity : ComponentActivity() {
    private lateinit var bleController: RealBleLockController
    private lateinit var store: AppStateStore

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, true)
        window.statusBarColor = Color.parseColor("#0D1322")
        window.navigationBarColor = Color.parseColor("#0D1322")
        WindowInsetsControllerCompat(window, window.decorView).apply {
            isAppearanceLightStatusBars = false
            isAppearanceLightNavigationBars = false
        }
        bleController = RealBleLockController(applicationContext)
        store = AppStateStore(applicationContext, bleController)
        setContent {
            LockboxApp(store = store, ble = bleController)
        }
    }
}
