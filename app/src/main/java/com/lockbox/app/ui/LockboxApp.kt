package com.lockbox.app.ui

import android.Manifest
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lockbox.app.ble.RealBleLockController
import com.lockbox.app.core.AppLanguage
import com.lockbox.app.core.BossThemePalette
import com.lockbox.app.core.GameCatalog
import com.lockbox.app.core.LocalAppLanguage
import com.lockbox.app.core.tr
import com.lockbox.app.data.AppStateStore
import kotlinx.coroutines.delay

enum class MainTab(val label: String, val icon: ImageVector) {
    DASHBOARD("首页", Icons.Default.Home),
    FOCUS("自律", Icons.Default.GridView),
    MARKET("商店", Icons.Default.ShoppingBag),
    PROFILE("我的", Icons.Default.Person);

    fun localizedLabel(lang: AppLanguage): String = when (this) {
        DASHBOARD -> tr(lang, "首页", "首頁", "Home")
        FOCUS -> tr(lang, "自律", "自律", "Focus")
        MARKET -> tr(lang, "商店", "商店", "Shop")
        PROFILE -> tr(lang, "我的", "我的", "Me")
    }
}

enum class SubPage {
    SETUP, LOCK_DETAIL, BOSS_DETAIL,
    FOCUS_TIMER, FATE_DRAW, DAILY_CHECK, ROULETTE, BOMB_DEFUSE, TIME_CAPSULE, QTE_CHECK,
    AI_CHAT, AI_SETTINGS, BLE_SCAN, GENERAL_SETTINGS
}

@Composable
fun LockboxApp(store: AppStateStore, ble: RealBleLockController) {
    var currentTab by remember { mutableStateOf(MainTab.DASHBOARD) }
    var subPage by remember { mutableStateOf<SubPage?>(null) }
    var previewBossId by remember { mutableStateOf("mob_01") }

    val requiredPermissions = remember {
        buildList {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                add(Manifest.permission.BLUETOOTH_SCAN)
                add(Manifest.permission.BLUETOOTH_CONNECT)
            } else {
                add(Manifest.permission.ACCESS_FINE_LOCATION)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                add(Manifest.permission.POST_NOTIFICATIONS)
            }
        }.toTypedArray()
    }
    val permLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { }

    LaunchedEffect(Unit) {
        permLauncher.launch(requiredPermissions)
    }

    LaunchedEffect(store.toastMessage) {
        if (store.toastMessage != null) {
            delay(2500)
            store.toastMessage = null
        }
    }

    // 系统返回键优先返回上一级界面，仅在首页根视图时退出软件
    BackHandler(enabled = subPage != null || currentTab != MainTab.DASHBOARD) {
        if (subPage != null) {
            subPage = null
        } else {
            currentTab = MainTab.DASHBOARD
        }
    }

    val activeBoss = GameCatalog.findEnemy(store.session?.bossId ?: previewBossId)
    val theme: BossThemePalette = store.resolveThemePalette(activeBoss.theme)

    val bleState by ble.connectionState.collectAsState()
    val battery by ble.batteryLevel.collectAsState()
    val mac by ble.connectedMac.collectAsState()

    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = theme.accent,
            background = Color(0xFF0D1322),
            surface = Color(0xFF161F33),
            surfaceVariant = Color(0xFF1D2842),
            onPrimary = Color.White,
            onBackground = Color(0xFFEEF2FA),
            onSurface = Color(0xFFEEF2FA),
            onSurfaceVariant = Color(0xFF94A3B8),
        )
    ) {
        CompositionLocalProvider(
            LocalContentColor provides Color(0xFFEEF2FA),
            LocalAppLanguage provides store.appLanguage,
        ) {
            val lang = LocalAppLanguage.current
            val imeVisible = WindowInsets.ime.getBottom(LocalDensity.current) > 0
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Brush.verticalGradient(listOf(theme.bgTint, Color(0xFF0D1322))))
                    .imePadding()
            ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // 顶部硬件状态条
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = mac?.let { "KS-CB ($it)" } ?: tr("未连接蓝牙锁盒", "未連接藍牙鎖盒", "Lockbox Disconnected"),
                        fontSize = 11.sp,
                        color = Color(0xFF8B9BB8),
                    )
                    Text(
                        text = "${battery?.let { "${it}%" } ?: "--%"} | ${bleState.name}",
                        fontSize = 11.sp,
                        color = if (battery != null && battery!! < 15) Color(0xFFFBBF24) else Color(0xFF8B9BB8),
                    )
                }

                Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    when (subPage) {
                        SubPage.SETUP -> SetupScreen(
                            store = store,
                            ble = ble,
                            previewBossId = previewBossId,
                            onSelectPreviewBoss = { previewBossId = it },
                            onBack = { subPage = null },
                            onLocked = { subPage = null; currentTab = MainTab.DASHBOARD },
                        )
                        SubPage.LOCK_DETAIL -> LockDetailScreen(store, ble, onBack = { subPage = null })
                        SubPage.BOSS_DETAIL -> BossDetailScreen(store, previewBossId, onBack = { subPage = null })
                        SubPage.FOCUS_TIMER -> FocusTimerScreen(store, onBack = { subPage = null })
                        SubPage.FATE_DRAW -> FateDrawScreen(store, onBack = { subPage = null })
                        SubPage.DAILY_CHECK -> DailyCheckScreen(store, onBack = { subPage = null })
                        SubPage.ROULETTE -> RouletteScreen(store, onBack = { subPage = null })
                        SubPage.BOMB_DEFUSE -> BombDefuseScreen(store, onBack = { subPage = null })
                        SubPage.TIME_CAPSULE -> TimeCapsuleScreen(store, onBack = { subPage = null })
                        SubPage.QTE_CHECK -> QteCheckScreen(store, onBack = { subPage = null })
                        SubPage.AI_CHAT -> AiChatScreen(store, onOpenSettings = { subPage = SubPage.AI_SETTINGS }, onBack = { subPage = null })
                        SubPage.AI_SETTINGS -> AiSettingsScreen(store, onBack = { subPage = null })
                        SubPage.BLE_SCAN -> BleScanScreen(store, ble, onBack = { subPage = null })
                        SubPage.GENERAL_SETTINGS -> GeneralSettingsScreen(store, onBack = { subPage = null })
                        null -> when (currentTab) {
                            MainTab.DASHBOARD -> DashboardScreen(
                                store = store,
                                theme = theme,
                                previewBoss = activeBoss,
                                onOpenBossDetail = { subPage = SubPage.BOSS_DETAIL },
                                onOpenLockOrSetup = {
                                    subPage = if (store.session != null) SubPage.LOCK_DETAIL else SubPage.SETUP
                                },
                                onGoCheck = { subPage = SubPage.DAILY_CHECK },
                            )
                            MainTab.FOCUS -> FocusTabScreen(store, onOpenSub = { subPage = it })
                            MainTab.MARKET -> MarketTabScreen(store)
                            MainTab.PROFILE -> ProfileTabScreen(store, ble, onOpenSub = { subPage = it })
                        }
                    }
                }
            }

            // 悬浮胶囊底部导航栏（仅在一级主 Tab 且键盘未弹出时显示，避免遮挡输入框）
            if (subPage == null && !imeVisible) {
                Surface(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                        .fillMaxWidth(),
                    shape = RoundedCornerShape(28.dp),
                    color = Color(0xDF141D30),
                    tonalElevation = 8.dp,
                ) {
                    Row(
                        modifier = Modifier.padding(vertical = 8.dp, horizontal = 8.dp),
                        horizontalArrangement = Arrangement.SpaceAround,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        MainTab.entries.forEach { tab ->
                            val selected = currentTab == tab && subPage == null
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(16.dp))
                                    .clickable {
                                        currentTab = tab
                                        subPage = null
                                    }
                                    .padding(horizontal = 12.dp, vertical = 4.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .background(if (selected) theme.accent else Color.Transparent),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = tab.icon,
                                        contentDescription = tab.localizedLabel(lang),
                                        tint = if (selected) Color.White else Color(0xFF8B9BB8),
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = tab.localizedLabel(lang),
                                    fontSize = 10.sp,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                    color = if (selected) theme.accent else Color(0xFF8B9BB8),
                                )
                            }
                        }
                    }
                }
            }

            // 全局 Toast
            store.toastMessage?.let { msg ->
                Surface(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 42.dp),
                    shape = RoundedCornerShape(999.dp),
                    color = Color(0xFF1E293B),
                ) {
                    Text(
                        text = msg,
                        color = Color.White,
                        fontSize = 12.sp,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    )
                }
            }
        }
        }
    }
}
