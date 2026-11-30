package com.lockbox.app.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Casino
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.lockbox.app.BuildConfig
import com.lockbox.app.core.FateCard
import com.lockbox.app.core.KaoyanWordBank
import com.lockbox.app.core.GameCatalog
import com.lockbox.app.core.LockLifecycleState
import com.lockbox.app.core.LockMode
import com.lockbox.app.core.tr
import com.lockbox.app.data.AppStateStore
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun FocusTabScreen(store: AppStateStore, onOpenSub: (SubPage) -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
            .padding(bottom = 96.dp),
    ) {
        Text(tr("自律与探索", "自律與探索", "Focus & Explore"), fontSize = 21.sp, fontWeight = FontWeight.ExtraBold, color = Color.White)
        Spacer(Modifier.height(10.dp))

        // 顶部状态总览卡片：连击倍率、SAN 理智值、今日进度
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = Color(0xFF161F33),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier.padding(14.dp),
                horizontalArrangement = Arrangement.SpaceAround,
            ) {
                StatPill(tr("连击倍率", "連擊倍率", "Combo"), "${"%.2f".format(store.comboMultiplier)}x", Color(0xFF2DD4BF))
                StatPill(tr("理智 SAN", "理智 SAN", "SAN"), "${store.san}/100", if (store.san < 30) Color(0xFFF87171) else Color(0xFF38BDF8))
                StatPill(tr("专注/日常", "專注/日常", "Focus/Daily"), "${store.dailyFocusCount}/6 · ${store.dailyTaskCount}/3", Color(0xFFFBBF24))
            }
        }

        Spacer(Modifier.height(12.dp))
        FocusBanner(tr("防切出专注中心", "防切出專注中心", "Anti-Switch Focus"), tr("设定 ${store.focusMinutesSetting} 分钟，切出后台即判败", "設定 ${store.focusMinutesSetting} 分鐘，切出背景即判敗", "${store.focusMinutesSetting}m timer · fails if you leave app"), Icons.Default.Timer, Color(0xFFF43F5E)) { onOpenSub(SubPage.FOCUS_TIMER) }
        FocusBanner(tr("每日命运牌库", "每日命運牌庫", "Fate Card Deck"), tr("3D 翻牌动画 · 50% 正面 · 纯独立随机", "3D 翻牌動畫 · 50% 正面 · 純獨立隨機", "3D flip · 50% positive · independent RNG"), Icons.Default.Psychology, Color(0xFFA855F7)) { onOpenSub(SubPage.FATE_DRAW) }
        FocusBanner(tr("日常习惯与日程核验", "日常習慣與日程核驗", "Daily Habits & Tasks"), tr("复盘与算术检查节点核验", "覆盤與算術檢查節點核驗", "Reflection & arithmetic check-in"), Icons.Default.CheckCircle, Color(0xFF10B981)) { onOpenSub(SubPage.DAILY_CHECK) }
        FocusBanner(tr("贪婪轮盘（6 发弹巢）", "貪婪輪盤（6 發彈巢）", "Greed Roulette (6-Chamber)"), tr("50 币入场 · 连押倍率翻倍或见好就收", "50 幣入場 · 連押倍率翻倍或見好就收", "50 coins entry · double or cash out"), Icons.Default.Casino, Color(0xFFF59E0B)) { onOpenSub(SubPage.ROULETTE) }
        FocusBanner(tr("60 秒限时拆弹", "60 秒限時拆彈", "60s Bomb Defusal"), tr("10 题快速校验 · 成功伤血 +80 币", "10 題快速校驗 · 成功傷血 +80 幣", "10 questions in 60s · 500 DMG + 80 coins"), Icons.Default.Warning, Color(0xFFEF4444)) { onOpenSub(SubPage.BOMB_DEFUSE) }
        FocusBanner(tr("加密时间胶囊日记", "加密時間膠囊日記", "Time Capsule Diary"), tr("锁定期间封存感悟，开盒瞬间一次性解封", "鎖定期間封存感悟，開盒瞬間一次性解封", "Sealed while locked, unlocked on release"), Icons.Default.EditNote, Color(0xFF38BDF8)) { onOpenSub(SubPage.TIME_CAPSULE) }
        FocusBanner(tr("自定义 QTE 核验", "自訂 QTE 核驗", "Custom QTE Check"), tr("题库共 ${store.qteBank.size} 题 · 60 秒限时作答", "題庫共 ${store.qteBank.size} 題 · 60 秒限時作答", "${store.qteBank.size} questions · 60s limit"), Icons.Default.Bolt, Color(0xFFEC4899)) { onOpenSub(SubPage.QTE_CHECK) }
    }
}

@Composable
private fun StatPill(label: String, value: String, color: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, fontSize = 11.sp, color = Color(0xFF94A3B8))
        Text(value, fontSize = 15.sp, fontWeight = FontWeight.ExtraBold, color = color)
    }
}

@Composable
private fun FocusBanner(title: String, sub: String, icon: ImageVector, accent: Color, onClick: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = Color(0xFF161F33),
        modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp).clickable { onClick() },
    ) {
        Row(
            modifier = Modifier
                .background(Brush.horizontalGradient(listOf(Color(0xFF161F33), accent.copy(alpha = 0.14f))))
                .padding(14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                Box(
                    modifier = Modifier.size(40.dp).clip(CircleShape).background(accent.copy(alpha = 0.18f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(icon, contentDescription = title, tint = accent, modifier = Modifier.size(20.dp))
                }
                Spacer(Modifier.size(12.dp))
                Column {
                    Text(title, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = Color.White)
                    Text(sub, fontSize = 11.sp, color = Color(0xFF94A3B8))
                }
            }
            Text("›", fontSize = 20.sp, color = Color(0xFF94A3B8))
        }
    }
}

@Composable
fun FocusTimerScreen(store: AppStateStore, onBack: () -> Unit) {
    var selectedMins by remember { mutableIntStateOf(store.focusMinutesSetting) }
    var running by remember { mutableStateOf(false) }
    var secondsLeft by remember { mutableIntStateOf(selectedMins * 60) }
    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(lifecycleOwner, running) {
        val obs = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP && running && store.strictAntiSwitch) {
                running = false
                store.comboMultiplier = 1.0
                store.applyBossRegen(300, "专注切出违规")
                store.showToast("检测到切出 App！专注判败，连击清零")
            }
        }
        lifecycleOwner.lifecycle.addObserver(obs)
        onDispose { lifecycleOwner.lifecycle.removeObserver(obs) }
    }

    LaunchedEffect(running) {
        while (running && secondsLeft > 0) {
            delay(1000)
            secondsLeft--
            if (secondsLeft == 0) {
                running = false
                store.ensureDailyCountersReset()
                store.dealDamage(if (selectedMins >= 45) 500 else 250, "FOCUS", "防切出专注 ${selectedMins}m")
                if (store.dailyFocusCount < 6) {
                    store.dailyFocusCount++
                    store.awardCoins(30, "专注奖励")
                }
                store.comboMultiplier = (store.comboMultiplier + 0.05).coerceAtMost(1.5)
                store.persistCoreState()
                store.showToast("专注完成！")
            }
        }
    }

    val totalSecs = (selectedMins * 60).coerceAtLeast(1)
    val progress = if (running) secondsLeft.toFloat() / totalSecs else 1f

    Column(modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        SubpageTopBar("防切出专注中心", onBack)
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(15, 25, 45, 60).forEach { m ->
                OutlinedButton(
                    onClick = { if (!running) { selectedMins = m; secondsLeft = m * 60 } },
                    enabled = !running,
                    modifier = Modifier.weight(1f),
                ) { Text("${m}m", fontSize = 11.sp) }
            }
        }
        Spacer(Modifier.height(14.dp))
        Surface(shape = RoundedCornerShape(20.dp), color = Color(0xFF161F33), modifier = Modifier.fillMaxWidth()) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(24.dp)) {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.size(170.dp)) {
                    CircularProgressIndicator(
                        progress = { progress },
                        modifier = Modifier.fillMaxSize(),
                        strokeWidth = 8.dp,
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = Color(0x26FFFFFF),
                    )
                    Text(
                        "%02d:%02d".format(secondsLeft / 60, secondsLeft % 60),
                        fontSize = 34.sp,
                        fontWeight = FontWeight.ExtraBold,
                        fontFamily = FontFamily.Monospace,
                        color = Color.White,
                    )
                }
                Spacer(Modifier.height(14.dp))
                Text("切出后台将判败并回血（防切出：${if (store.strictAntiSwitch) "开启" else "关闭"}）", fontSize = 11.sp, color = Color(0xFF94A3B8))
                Spacer(Modifier.height(14.dp))
                Button(
                    onClick = {
                        if (store.lockState != LockLifecycleState.LOCKED) store.showToast("请先上锁")
                        else { secondsLeft = selectedMins * 60; running = true }
                    },
                    enabled = !running,
                    modifier = Modifier.fillMaxWidth(),
                ) { Text(if (running) "专注进行中..." else "开始 $selectedMins 分钟专注") }
            }
        }
    }
}

@Composable
fun FateDrawScreen(store: AppStateStore, onBack: () -> Unit) {
    var shuffling by remember { mutableStateOf(false) }
    var lastCard by remember { mutableStateOf<FateCard?>(null) }
    val scope = rememberCoroutineScope()
    val rot by animateFloatAsState(targetValue = if (shuffling) 360f else 0f, animationSpec = tween(700), label = "flip")
    val pulse by animateFloatAsState(targetValue = if (shuffling) 0.92f else 1.0f, animationSpec = tween(350), label = "pulse")
    val baseH = store.session?.baseHours ?: 48.0
    val scaleK = (baseH / 48.0).coerceIn(0.25, 2.5)

    val rarityColor = when (lastCard?.rarity) {
        "SSR" -> Color(0xFFFBBF24)
        "SR" -> Color(0xFFF43F5E)
        "R" -> Color(0xFF38BDF8)
        "特殊" -> Color(0xFFA855F7)
        else -> Color(0xFF64748B)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
            .padding(bottom = 28.dp),
    ) {
        SubpageTopBar("每日命运牌库", onBack)
        Text("纯独立加权随机 · 当前动态缩放 K = ${"%.2f".format(scaleK)}", fontSize = 12.sp, color = Color(0xFF94A3B8))
        Spacer(Modifier.height(10.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(210.dp)
                .graphicsLayer {
                    rotationY = rot
                    scaleX = pulse
                    scaleY = pulse
                    cameraDistance = 12f * density
                }
                .clip(RoundedCornerShape(22.dp))
                .background(
                    Brush.linearGradient(
                        if (shuffling) listOf(Color(0xFF1E1B4B), Color(0xFF312E81), Color(0xFF0F172A))
                        else listOf(rarityColor.copy(alpha = 0.28f), Color(0xFF1E293B), Color(0xFF0B101D))
                    )
                )
                .border(2.dp, if (shuffling) Color(0xFF818CF8) else rarityColor, RoundedCornerShape(22.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center, modifier = Modifier.padding(18.dp)) {
                if (shuffling) {
                    Icon(Icons.Default.Casino, contentDescription = null, tint = Color(0xFFA5B4FC), modifier = Modifier.size(38.dp))
                    Spacer(Modifier.height(8.dp))
                    Text("星辰洗牌中 · 命运正在降临...", fontWeight = FontWeight.Bold, color = Color.White)
                } else if (lastCard != null) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(rarityColor.copy(alpha = 0.22f))
                            .border(1.dp, rarityColor, RoundedCornerShape(999.dp))
                            .padding(horizontal = 12.dp, vertical = 4.dp),
                    ) {
                        Text(lastCard!!.rarity, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, color = rarityColor)
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(lastCard!!.name, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold, color = Color.White)
                    Spacer(Modifier.height(6.dp))
                    Text(lastCard!!.desc, fontSize = 13.sp, color = Color(0xFFE2E8F0))
                } else {
                    Text("点击下方按钮抽取今日命运卡", color = Color(0xFF94A3B8))
                }
            }
        }
        Spacer(Modifier.height(14.dp))
        Button(
            onClick = {
                if (store.lockState != LockLifecycleState.LOCKED) { store.showToast("请先上锁"); return@Button }
                shuffling = true
                scope.launch {
                    delay(700)
                    shuffling = false
                    lastCard = store.drawFateCard()
                }
            },
            enabled = !shuffling,
            modifier = Modifier.fillMaxWidth().height(48.dp),
        ) { Text("抽取命运卡（立即生效）", fontWeight = FontWeight.Bold) }

        Spacer(Modifier.height(16.dp))
        Text("最近 10 条抽卡记录", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color.White)
        Spacer(Modifier.height(6.dp))
        if (store.fateHistory.isEmpty()) {
            Text("暂无抽卡记录", fontSize = 12.sp, color = Color(0xFF64748B))
        } else {
            store.fateHistory.forEach { rec ->
                Surface(shape = RoundedCornerShape(12.dp), color = Color(0xFF161F33), modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp)) {
                    Text(rec, fontSize = 12.sp, color = Color(0xFFCBD5E1), modifier = Modifier.padding(10.dp))
                }
            }
        }
    }
}

@Composable
fun DailyCheckScreen(store: AppStateStore, onBack: () -> Unit) {
    val pendingPair = store.pendingScheduleCheck
    val activeDateKey = pendingPair?.first ?: store.todayDateKey()
    val pendingSchedules = store.schedules[activeDateKey]?.filter { !it.done }.orEmpty()
    var selectedScheduleId by remember(pendingPair) { mutableStateOf(pendingPair?.second) }
    var note by remember { mutableStateOf("") }
    var math by remember { mutableStateOf("") }

    Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
        SubpageTopBar("检查节点核验", { store.pendingScheduleCheck = null; onBack() })
        if (pendingSchedules.isNotEmpty()) {
            Text("当前核验目标：", fontSize = 12.sp, color = Color(0xFF94A3B8))
            Spacer(Modifier.height(4.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedButton(onClick = { selectedScheduleId = null }) {
                    Text(if (selectedScheduleId == null) "✓ 日常打卡" else "日常打卡", fontSize = 11.sp)
                }
                pendingSchedules.take(2).forEach { sch ->
                    val sel = selectedScheduleId == sch.id
                    OutlinedButton(onClick = { selectedScheduleId = sch.id }) {
                        Text(if (sel) "✓ ${sch.title.take(6)}" else sch.title.take(6), fontSize = 11.sp)
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
        }
        OutlinedTextField(
            value = note,
            onValueChange = { note = it },
            label = { Text("复盘内容（至少8字）", color = Color(0xFF94A3B8)) },
            colors = OutlinedTextFieldDefaults.colors(focusedTextColor = Color.White, unfocusedTextColor = Color.White),
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = math,
            onValueChange = { math = it },
            label = { Text("防误触校验：18 + 27 = ?", color = Color(0xFF94A3B8)) },
            colors = OutlinedTextFieldDefaults.colors(focusedTextColor = Color.White, unfocusedTextColor = Color.White),
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
        )
        Spacer(Modifier.height(12.dp))
        Button(
            onClick = {
                if (note.trim().length < 8) { store.showToast("复盘至少 8 个字"); return@Button }
                if (math.trim() != "45") { store.showToast("算术校验错误"); return@Button }
                if (selectedScheduleId != null) {
                    store.completeSchedule(activeDateKey, selectedScheduleId!!)
                } else {
                    if (store.lockState != LockLifecycleState.LOCKED) {
                        store.showToast("请先上锁后再进行日常核验结算")
                        return@Button
                    }
                    store.ensureDailyCountersReset()
                    store.dealDamage(450, "DAILY", "检查节点打卡")
                    if (store.dailyTaskCount < 3) {
                        store.dailyTaskCount++
                        store.awardCoins(60, "日常奖励")
                    }
                }
                store.pendingScheduleCheck = null
                store.showToast("核验通过")
                onBack()
            },
            modifier = Modifier.fillMaxWidth(),
        ) { Text("提交核验并结算") }
    }
}

@Composable
fun RouletteScreen(store: AppStateStore, onBack: () -> Unit) {
    var activeRun by remember { mutableStateOf(false) }
    var round by remember { mutableIntStateOf(0) }
    var pot by remember { mutableIntStateOf(0) }
    var statusText by remember { mutableStateOf("投入 50 币开启 6 发左轮对赌") }
    var spinning by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val rot by animateFloatAsState(targetValue = if (spinning) 720f else 0f, animationSpec = tween(550), label = "spin")

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
            .padding(bottom = 28.dp),
    ) {
        SubpageTopBar("贪婪轮盘（连押对赌）", onBack)
        Surface(shape = RoundedCornerShape(18.dp), color = Color(0xFF161F33), modifier = Modifier.fillMaxWidth()) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(20.dp)) {
                Box(
                    modifier = Modifier
                        .size(120.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.2f))
                        .graphicsLayer { rotationZ = rot },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(if (activeRun) "第 ${round + 1}/6 弹" else "50 币", fontWeight = FontWeight.ExtraBold, color = Color.White)
                }
                Spacer(Modifier.height(12.dp))
                Text("当前奖池：$pot 金币", fontSize = 18.sp, fontWeight = FontWeight.ExtraBold, color = Color(0xFFFBBF24))
                Text(statusText, fontSize = 12.sp, color = Color(0xFFCBD5E1), modifier = Modifier.padding(vertical = 8.dp))
                if (!activeRun) {
                    Button(onClick = {
                        if (store.coins < 50) store.showToast("金币不足 50")
                        else {
                            store.coins -= 50
                            store.persistCoreState()
                            activeRun = true; round = 0; pot = 50
                            statusText = "已入场！点击扣动扳机（中弹则 Boss 回血 300 HP）"
                        }
                    }, modifier = Modifier.fillMaxWidth()) { Text("投入 50 币入场") }
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                spinning = true
                                scope.launch {
                                    delay(550)
                                    spinning = false
                                    val hitBullet = (1..6).random() == 1
                                    if (hitBullet) {
                                        activeRun = false; pot = 0
                                        store.applyBossRegen(300, "贪婪轮盘踩雷")
                                        store.recordRouletteResult("第 ${round + 1} 发中弹！奖池清零，Boss 回血 300 HP")
                                        statusText = "空包失效！中弹炸池，Boss 回血 300 HP"
                                    } else {
                                        round++
                                        pot *= 2
                                        statusText = "安全过关！奖池翻倍至 $pot 金币"
                                        if (round >= 3) {
                                            store.coins += pot; activeRun = false
                                            store.persistCoreState()
                                            store.recordRouletteResult("连赢 3 轮全身而退，立即入账 +$pot 金币")
                                            statusText = "连赢 3 轮全身而退！入账 $pot 金币"
                                        }
                                    }
                                }
                            },
                            enabled = !spinning,
                            modifier = Modifier.weight(1f),
                        ) { Text("扣动扳机") }
                        OutlinedButton(
                            onClick = {
                                store.coins += pot
                                store.persistCoreState()
                                store.recordRouletteResult("第 $round 轮见好就收，入账 +$pot 金币")
                                statusText = "见好就收！入账 $pot 金币"
                                activeRun = false; pot = 0
                            },
                            enabled = !spinning && round > 0,
                            modifier = Modifier.weight(1f),
                        ) { Text("见好就收") }
                    }
                }
            }
        }
        Spacer(Modifier.height(16.dp))
        Text("最近 10 条轮盘记录", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color.White)
        Spacer(Modifier.height(6.dp))
        if (store.rouletteHistory.isEmpty()) {
            Text("暂无轮盘记录", fontSize = 12.sp, color = Color(0xFF64748B))
        } else {
            store.rouletteHistory.forEach { rec ->
                Surface(shape = RoundedCornerShape(12.dp), color = Color(0xFF161F33), modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp)) {
                    Text(rec, fontSize = 12.sp, color = Color(0xFFCBD5E1), modifier = Modifier.padding(10.dp))
                }
            }
        }
    }
}

@Composable
fun BombDefuseScreen(store: AppStateStore, onBack: () -> Unit) {
    val useKaoyan = BuildConfig.ENABLE_KAOYAN_VOCAB
    val context = LocalContext.current
    val wordPool = remember(useKaoyan) {
        if (useKaoyan) KaoyanWordBank.loadFromAssets(context) else emptyList()
    }

    fun nextQuestion(): Triple<String, String, List<String>> {
        if (useKaoyan && wordPool.size >= 4) {
            val target = wordPool.random()
            val distractors = wordPool.filter { it.word != target.word }.shuffled().take(3).map { it.meaning }
            val options = (distractors + target.meaning).shuffled()
            return Triple(target.word, target.meaning, options)
        } else {
            val op = (0..2).random()
            val (prompt, ans) = when (op) {
                0 -> {
                    val a = (15..89).random()
                    val b = (12..79).random()
                    "$a + $b = ?" to (a + b)
                }
                1 -> {
                    val a = (45..135).random()
                    val b = (11..44).random()
                    "$a - $b = ?" to (a - b)
                }
                else -> {
                    val a = (6..18).random()
                    val b = (4..14).random()
                    "$a × $b = ?" to (a * b)
                }
            }
            val wrongs = mutableSetOf<Int>()
            while (wrongs.size < 3) {
                val delta = listOf(-12, -10, -8, -5, -3, -2, -1, 1, 2, 3, 5, 8, 10, 12).random()
                val cand = (ans + delta).coerceAtLeast(1)
                if (cand != ans) wrongs.add(cand)
            }
            val options = (wrongs.map { it.toString() } + ans.toString()).shuffled()
            return Triple(prompt, ans.toString(), options)
        }
    }

    var question by remember { mutableStateOf(nextQuestion()) }
    var correctCount by remember { mutableIntStateOf(0) }
    var secondsLeft by remember { mutableIntStateOf(60) }
    var active by remember { mutableStateOf(false) }

    LaunchedEffect(active) {
        while (active && secondsLeft > 0) {
            delay(1000)
            secondsLeft--
            if (secondsLeft == 0) {
                active = false
                store.san = (store.san - 5).coerceAtLeast(0)
                store.applyBossRegen(200, "拆弹超时爆炸")
                store.showToast("拆弹超时！SAN -5，Boss 回血 200")
            }
        }
    }

    Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 28.dp)) {
        SubpageTopBar(if (useKaoyan) "60 秒考研单词拆弹" else "60 秒限时心算拆弹", onBack)
        Surface(shape = RoundedCornerShape(18.dp), color = Color(0xFF161F33), modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("剩余时间：${secondsLeft}s", fontWeight = FontWeight.Bold, color = Color(0xFFF87171))
                    Text("进度：$correctCount / 10", fontWeight = FontWeight.Bold, color = Color(0xFF2DD4BF))
                }
                Spacer(Modifier.height(10.dp))
                if (!active) {
                    Text(
                        if (useKaoyan) "规则：60 秒内从随机考研词汇中选对 10 个中文释义即可成功拆弹。"
                        else "规则：60 秒内连续选对 10 道心算选择题即可成功拆弹。",
                        fontSize = 12.sp,
                        color = Color(0xFF94A3B8),
                    )
                    Spacer(Modifier.height(12.dp))
                    Button(
                        onClick = {
                            correctCount = 0
                            secondsLeft = 60
                            question = nextQuestion()
                            active = true
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text(if (useKaoyan) "启动 60 秒考研单词拆弹" else "启动 60 秒限时心算拆弹") }
                } else {
                    Text(
                        if (useKaoyan) "请选择单词的正确释义：" else "请选择正确的计算结果：",
                        fontSize = 12.sp,
                        color = Color(0xFF94A3B8),
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(question.first, fontSize = 26.sp, fontWeight = FontWeight.ExtraBold, color = Color.White)
                    Spacer(Modifier.height(12.dp))
                    question.third.forEach { opt ->
                        OutlinedButton(
                            onClick = {
                                if (opt == question.second) {
                                    correctCount++
                                    if (correctCount >= 10) {
                                        active = false
                                        store.dealDamage(500, "QTE", if (useKaoyan) "考研单词拆弹成功" else "限时心算拆弹成功")
                                        store.awardCoins(80, "拆弹奖励")
                                        store.showToast("拆弹成功！伤害 500 HP，+80 币")
                                        onBack()
                                    } else {
                                        question = nextQuestion()
                                    }
                                } else {
                                    store.showToast("选错了：${question.first} 正确答案为「${question.second}」")
                                    question = nextQuestion()
                                }
                            },
                            modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                        ) {
                            Text(opt, fontSize = 13.sp, color = Color.White, modifier = Modifier.padding(vertical = 4.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun TimeCapsuleScreen(store: AppStateStore, onBack: () -> Unit) {
    var draft by remember { mutableStateOf("") }
    Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 28.dp)) {
        SubpageTopBar("加密时间胶囊日记", onBack)
        OutlinedTextField(
            value = draft,
            onValueChange = { draft = it },
            label = { Text("写下此刻的心境或自律感悟（锁定期间加密封存）", color = Color(0xFF94A3B8)) },
            colors = OutlinedTextFieldDefaults.colors(focusedTextColor = Color.White, unfocusedTextColor = Color.White),
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(8.dp))
        Button(onClick = {
            if (draft.isNotBlank()) { store.addDiaryEntry(draft); draft = "" }
        }, modifier = Modifier.fillMaxWidth()) { Text("封存时间胶囊 (+15币 / +5 SAN)") }

        Spacer(Modifier.height(14.dp))
        Text("胶囊列表 (${store.diaryEntries.size})", fontWeight = FontWeight.Bold, color = Color.White)
        Spacer(Modifier.height(6.dp))
        store.diaryEntries.forEach { entry ->
            Surface(shape = RoundedCornerShape(14.dp), color = Color(0xFF161F33), modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
                Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        if (entry.sealed) Icons.Default.Lock else Icons.Default.LockOpen,
                        contentDescription = null,
                        tint = if (entry.sealed) Color(0xFFFBBF24) else Color(0xFF2DD4BF),
                    )
                    Spacer(Modifier.size(10.dp))
                    Column {
                        Text(entry.dateText, fontSize = 11.sp, color = Color(0xFF94A3B8))
                        Text(if (entry.sealed) "已加密封存 — 正式开锁清算后自动解封" else entry.text, fontSize = 13.sp, color = Color.White)
                    }
                }
            }
        }
    }
}

@Composable
fun QteCheckScreen(store: AppStateStore, onBack: () -> Unit) {
    val q = remember { store.qteBank.randomOrNull() ?: GameCatalog.defaultQteBank.first() }
    var ans by remember { mutableStateOf("") }
    var secondsLeft by remember { mutableIntStateOf(60) }
    var timedOut by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        while (secondsLeft > 0) {
            delay(1000)
            secondsLeft--
        }
        if (!timedOut) {
            timedOut = true
            store.san = (store.san - 5).coerceAtLeast(0)
            store.applyBossRegen(150, "QTE 核验超时")
            store.persistCoreState()
            store.showToast("QTE 核验超时！SAN -5，Boss 回血 150")
        }
    }

    Column(modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        SubpageTopBar(tr("自定义 QTE 核验", "自訂 QTE 核驗", "Custom QTE Check"), onBack)
        Text(
            if (timedOut) tr("已超时失败", "已超時失敗", "Timed out")
            else tr("限时剩余：${secondsLeft}s", "限時剩餘：${secondsLeft}s", "Time left: ${secondsLeft}s"),
            fontSize = 12.sp,
            color = if (timedOut) Color(0xFFF87171) else Color(0xFFFBBF24),
        )
        Spacer(Modifier.height(6.dp))
        Text("${tr("题目", "題目", "Question")}：${q.question}", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Color.White)
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = ans,
            onValueChange = { ans = it },
            label = { Text(tr("输入正确答案", "輸入正確答案", "Enter answer"), color = Color(0xFF94A3B8)) },
            colors = OutlinedTextFieldDefaults.colors(focusedTextColor = Color.White, unfocusedTextColor = Color.White),
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            enabled = !timedOut,
        )
        Spacer(Modifier.height(10.dp))
        Button(
            enabled = !timedOut,
            onClick = {
                if (store.lockState != LockLifecycleState.LOCKED) {
                    store.showToast("请先上锁后再进行 QTE 核验")
                    return@Button
                }
                if (ans.trim() == q.answer) {
                    store.dealDamage(180, "QTE", "QTE 核验")
                    store.awardCoins(25, "QTE 奖励")
                    store.showToast("QTE 通过")
                    onBack()
                } else store.showToast("答案错误")
            },
            modifier = Modifier.fillMaxWidth(),
        ) { Text(tr("提交校验", "提交校驗", "Submit")) }
    }
}

@Composable
fun MarketTabScreen(store: AppStateStore) {
    var subTab by remember { mutableIntStateOf(0) } // 0=道具, 1=荣誉, 2=背包
    var inspectedItem by remember { mutableStateOf<com.lockbox.app.core.MarketItem?>(null) }
    val isEndless = store.session?.mode == LockMode.ENDLESS

    Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 96.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(tr("商店中心", "商店中心", "Market"), fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, color = Color.White)
            Text("${store.coins} ${tr("币", "幣", "Coins")} | ${store.honorPoints} ${tr("荣誉", "榮譽", "Honor")}", fontSize = 12.sp, color = Color(0xFFFBBF24))
        }
        Spacer(Modifier.height(10.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(
                tr("道具商店", "道具商店", "Items"),
                tr("荣誉商店", "榮譽商店", "Honor"),
                tr("背包", "背包", "Bag"),
            ).forEachIndexed { i, t ->
                Button(
                    onClick = { subTab = i },
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (subTab == i) MaterialTheme.colorScheme.primary else Color(0xFF1D2842),
                        contentColor = Color.White,
                    ),
                ) { Text(t, fontSize = 12.sp, color = Color.White) }
            }
        }
        Spacer(Modifier.height(12.dp))

        if (subTab == 0) {
            if (store.loanActive) {
                Surface(shape = RoundedCornerShape(16.dp), color = Color(0xFF3B1219), modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp)) {
                    Row(modifier = Modifier.padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(tr("黑市高利贷待偿还", "黑市高利貸待償還", "Unpaid Market Loan"), fontWeight = FontWeight.Bold, color = Color(0xFFFCA5A5), fontSize = 13.sp)
                            Text(tr("需还 450 金币，未还前无法通关", "需還 450 金幣，未還前無法通關", "450 coins required before unlock"), fontSize = 11.sp, color = Color(0xFFE2E8F0))
                        }
                        Button(
                            onClick = { store.repayLoan() },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFEF4444)),
                        ) { Text(tr("还款 450", "還款 450", "Repay 450"), fontSize = 11.sp) }
                    }
                }
            }
            Surface(shape = RoundedCornerShape(18.dp), color = Color(0xFF161F33), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text("常驻基础补给", fontWeight = FontWeight.Bold, color = Color.White)
                    Spacer(Modifier.height(10.dp))
                    ShopGrid3(items = GameCatalog.permanentSupplies, store = store, onInspect = { inspectedItem = it })
                }
            }
            Spacer(Modifier.height(12.dp))
            Surface(shape = RoundedCornerShape(18.dp), color = Color(0xFF161F33), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text("今日黑市货架", fontWeight = FontWeight.Bold, color = Color.White)
                    Spacer(Modifier.height(10.dp))
                    ShopGrid3(items = GameCatalog.randomMarketPool, store = store, onInspect = { inspectedItem = it })
                }
            }
            if (isEndless) {
                Spacer(Modifier.height(12.dp))
                Surface(shape = RoundedCornerShape(18.dp), color = Color(0xFF161F33), modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text("无尽模式 30:1 限时释放券", fontWeight = FontWeight.Bold, color = Color.White)
                        GameCatalog.releaseVouchers.forEach { v ->
                            Row(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text(v.label, fontSize = 12.sp, color = Color.White)
                                OutlinedButton(onClick = {
                                    store.redeemEndlessVoucher(v)
                                }) { Text("${v.costShards} ${tr("碎片", "碎片", "Shards")}", fontSize = 11.sp) }
                            }
                        }
                    }
                }
            }
        } else if (subTab == 1) {
            GameCatalog.honorShopItems.forEach { item ->
                val owned = item.id in store.ownedHonorIds
                Surface(shape = RoundedCornerShape(16.dp), color = Color(0xFF161F33), modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
                    Row(modifier = Modifier.padding(14.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(item.name, fontWeight = FontWeight.Bold, color = Color.White)
                            Text(item.desc, fontSize = 11.sp, color = Color(0xFF94A3B8))
                        }
                        Button(onClick = {
                            if (owned) {
                                if (item.category == "称号") store.equippedTitle = item.name.removePrefix("称号：")
                                if (item.category == "外观") store.equippedFrame = item.id
                                store.persistCoreState()
                                store.showToast("已装备 ${item.name}")
                            } else if (store.honorPoints >= item.costHonor) {
                                store.honorPoints -= item.costHonor
                                store.ownedHonorIds.add(item.id)
                                if (item.category == "称号") store.equippedTitle = item.name.removePrefix("称号：")
                                if (item.category == "外观") store.equippedFrame = item.id
                                store.persistCoreState()
                                store.showToast("兑换成功")
                            } else store.showToast("荣誉点不足")
                        }) { Text(if (owned) tr("装备", "裝備", "Equip") else "${item.costHonor} ${tr("荣誉", "榮譽", "Honor")}", fontSize = 11.sp) }
                    }
                }
            }
        } else {
            if (store.inventory.isEmpty()) {
                Text("背包为空", color = Color(0xFF94A3B8))
            } else {
                store.inventory.forEach { (k, v) ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color(0xFF161F33),
                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(k, fontWeight = FontWeight.Bold, color = Color.White, fontSize = 13.sp)
                                Text("数量：$v", fontSize = 11.sp, color = Color(0xFF94A3B8))
                            }
                            Button(onClick = { store.useInventoryItem(k) }) {
                                Text("使用", fontSize = 11.sp)
                            }
                        }
                    }
                }
            }
        }
    }

    inspectedItem?.let { item ->
        AlertDialog(
            onDismissRequest = { inspectedItem = null },
            containerColor = Color(0xFF161F33),
            title = { Text(item.name, color = Color.White, fontWeight = FontWeight.Bold) },
            text = { Text("${item.school}\n\n${item.desc}", color = Color(0xFFCBD5E1), fontSize = 13.sp) },
            confirmButton = {
                Button(onClick = {
                    store.purchaseMarketItem(item)
                    inspectedItem = null
                }) { Text(if (item.basePrice == 0) tr("立即触发", "立即觸發", "Trigger") else "${tr("支付", "支付", "Pay")} ${item.basePrice} ${tr("币", "幣", "Coins")}") }
            },
            dismissButton = {
                TextButton(onClick = { inspectedItem = null }) { Text("关闭") }
            },
        )
    }
}

@Composable
private fun ShopGrid3(
    items: List<com.lockbox.app.core.MarketItem>,
    store: AppStateStore,
    onInspect: (com.lockbox.app.core.MarketItem) -> Unit,
) {
    val rows = items.chunked(3)
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        rows.forEach { rowItems ->
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                rowItems.forEach { item ->
                    val owned = store.inventory[item.name] ?: 0
                    val icon = when (item.id) {
                        "sup_xray" -> Icons.Default.Visibility
                        "sup_break" -> Icons.Default.LockOpen
                        "sup_defrost" -> Icons.Default.LocalFireDepartment
                        "mkt_shield" -> Icons.Default.Shield
                        "mkt_cut1h" -> Icons.Default.Bolt
                        else -> Icons.Default.ShoppingBag
                    }
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = Color(0xFF0E1525),
                        modifier = Modifier.weight(1f).clickable { onInspect(item) },
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 10.dp),
                        ) {
                            Box(
                                modifier = Modifier.size(36.dp).background(Color(0x1FFFFFFF), RoundedCornerShape(10.dp)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(icon, contentDescription = item.name, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(item.name, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color.White, maxLines = 1)
                            Text(
                                if (owned > 0) "拥有 $owned" else if (item.basePrice == 0) "特殊" else "${item.basePrice} 币",
                                fontSize = 10.sp,
                                color = if (owned > 0) Color(0xFF2DD4BF) else Color(0xFFFBBF24),
                            )
                        }
                    }
                }
                repeat(3 - rowItems.size) {
                    Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}
