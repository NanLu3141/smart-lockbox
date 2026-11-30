package com.lockbox.app.ui

import android.graphics.BitmapFactory
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AcUnit
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lockbox.app.R
import com.lockbox.app.ble.RealBleLockController
import com.lockbox.app.core.AppLanguage
import com.lockbox.app.core.BossTemplate
import com.lockbox.app.core.BossThemePalette
import com.lockbox.app.core.GameCatalog
import com.lockbox.app.core.LocalAppLanguage
import com.lockbox.app.core.LockLifecycleState
import com.lockbox.app.core.LockMode
import com.lockbox.app.core.RemotePermissions
import com.lockbox.app.core.UnlockCodeUtil
import com.lockbox.app.core.WardenMode
import com.lockbox.app.core.formatMinutesTextLocalized
import com.lockbox.app.core.localizedLabel
import com.lockbox.app.core.tr
import com.lockbox.app.data.AppStateStore
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

fun bossDrawableRes(bossId: String): Int = when (bossId) {
    "boss_01", "mob_01", "mob_07" -> R.drawable.boss_01
    "boss_02", "mob_02" -> R.drawable.boss_02
    "boss_03", "mob_03" -> R.drawable.boss_03
    "boss_04", "mob_04" -> R.drawable.boss_04
    "boss_05", "mob_05" -> R.drawable.boss_05
    "boss_06", "mob_09" -> R.drawable.boss_06
    "boss_07", "mob_06" -> R.drawable.boss_07
    "boss_08", "mob_08" -> R.drawable.boss_08
    "boss_09", "mob_10" -> R.drawable.boss_09
    else -> R.drawable.boss_01
}

@Composable
fun UserAvatarCircle(avatarPath: String?, sizeDp: Int = 40) {
    val bmp = remember(avatarPath) {
        avatarPath?.let { path ->
            try { BitmapFactory.decodeFile(path)?.asImageBitmap() } catch (_: Exception) { null }
        }
    }
    Box(
        modifier = Modifier
            .size(sizeDp.dp)
            .clip(CircleShape)
            .background(Color(0xFF1D2842))
            .border(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.7f), CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        if (bmp != null) {
            Image(
                bitmap = bmp,
                contentDescription = "用户头像",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Icon(Icons.Default.Person, contentDescription = "默认头像", tint = Color.White, modifier = Modifier.size((sizeDp * 0.55f).dp))
        }
    }
}

@Composable
fun SubpageTopBar(title: String, onBack: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回", tint = Color.White)
        }
        Text(title, fontSize = 17.sp, fontWeight = FontWeight.Bold, color = Color.White)
    }
}

@Composable
fun DashboardScreen(
    store: AppStateStore,
    theme: BossThemePalette,
    previewBoss: BossTemplate,
    onOpenBossDetail: () -> Unit,
    onOpenLockOrSetup: () -> Unit,
    onGoCheck: () -> Unit,
) {
    val s = store.session
    val lang = LocalAppLanguage.current
    val todayKey = store.todayDateKey(store.nowTickMs)
    var lastTodayKey by remember { mutableStateOf(todayKey) }
    var selectedDate by remember { mutableStateOf(todayKey) }
    LaunchedEffect(todayKey) {
        if (selectedDate == lastTodayKey) {
            selectedDate = todayKey
        }
        lastTodayKey = todayKey
    }
    var showAddSchedule by remember { mutableStateOf(false) }
    var newScheduleText by remember { mutableStateOf("") }

    val lockedText = formatMinutesTextLocalized(store.clockAnchor.accumulatedLockedMs / 60_000L, lang)
    val daySchedules = store.schedules[selectedDate].orEmpty()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
            .padding(bottom = 96.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column {
                val hourOfDay = remember(store.nowTickMs / 60_000L) {
                    java.util.Calendar.getInstance().apply { timeInMillis = store.nowTickMs }.get(java.util.Calendar.HOUR_OF_DAY)
                }
                val greetingText = when (hourOfDay) {
                    in 5..10 -> tr("早上好，愿你今天顺利", "早安，願你今天順利", "Good morning, stay focused")
                    in 11..13 -> tr("中午好，记得适当休息", "午安，記得適當休息", "Good afternoon, take a short rest")
                    in 14..17 -> tr("下午好，保持专注节奏", "下午好，保持專注節奏", "Stay in the flow this afternoon")
                    in 18..22 -> tr("晚上好，今日自律进展如何", "晚上好，今日自律進展如何", "Good evening, how's your progress?")
                    else -> tr("夜深了，早点休息别熬夜", "夜深了，早點休息別熬夜", "Late night, remember to rest")
                }
                Text(store.userName, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold, color = Color.White)
                Text(greetingText, fontSize = 12.sp, color = Color(0xFF94A3B8))
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Surface(shape = RoundedCornerShape(999.dp), color = Color(0xFF161F33)) {
                    Text(
                        tr("${store.coins} 金币", "${store.coins} 金幣", "${store.coins} Coins"),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFFFBBF24),
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    )
                }
                UserAvatarCircle(store.userAvatarPath, 38)
            }
        }

        Spacer(Modifier.height(12.dp))

        // 7日可点击日历条（随 store.nowTickMs 跨午夜自动刷新）
        val weekLocale = if (lang == AppLanguage.EN) Locale.ENGLISH else Locale.SIMPLIFIED_CHINESE
        val fmtKey = remember { SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()) }
        val fmtDay = remember { SimpleDateFormat("d", Locale.getDefault()) }
        val fmtWeek = remember(weekLocale) { SimpleDateFormat("EE", weekLocale) }
        val baseCal = remember(todayKey) {
            Calendar.getInstance().apply {
                timeInMillis = store.nowTickMs
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            for (offset in -3..3) {
                val d = remember(todayKey, offset) {
                    (baseCal.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, offset) }.time
                }
                val key = fmtKey.format(d)
                val active = key == selectedDate
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .background(if (active) Color(0x1FFFFFFF) else Color.Transparent)
                        .border(1.dp, if (active) theme.accent else Color.Transparent, RoundedCornerShape(14.dp))
                        .clickable { selectedDate = key }
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                ) {
                    Text(fmtDay.format(d), fontWeight = FontWeight.Bold, color = if (active) theme.accent else Color.White)
                    Text(fmtWeek.format(d).take(2), fontSize = 10.sp, color = Color(0xFF94A3B8))
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        // 当日任务与日程
        Surface(shape = RoundedCornerShape(18.dp), color = Color(0xFF161F33), modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(12.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        tr(
                            "$selectedDate 日程 (${daySchedules.count { it.done }}/${daySchedules.size})",
                            "$selectedDate 日程 (${daySchedules.count { it.done }}/${daySchedules.size})",
                            "$selectedDate Tasks (${daySchedules.count { it.done }}/${daySchedules.size})",
                        ),
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        color = Color.White,
                    )
                    TextButton(onClick = { showAddSchedule = !showAddSchedule }) {
                        Text(tr("+ 添加日程", "+ 新增日程", "+ Add"))
                    }
                }
                if (showAddSchedule) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = newScheduleText,
                            onValueChange = { newScheduleText = it },
                            placeholder = { Text(tr("输入日程内容", "輸入日程內容", "Enter task"), color = Color(0xFF64748B)) },
                            colors = OutlinedTextFieldDefaults.colors(focusedTextColor = Color.White, unfocusedTextColor = Color.White),
                            modifier = Modifier.weight(1f),
                            singleLine = true,
                        )
                        Spacer(Modifier.width(8.dp))
                        Button(onClick = {
                            if (newScheduleText.isNotBlank()) {
                                store.addSchedule(selectedDate, newScheduleText, 30)
                                newScheduleText = ""
                                showAddSchedule = false
                            }
                        }) { Text(tr("保存", "儲存", "Save")) }
                    }
                }
                daySchedules.forEach { item ->
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(item.title, fontSize = 12.sp, color = if (item.done) Color(0xFF64748B) else Color.White)
                        if (item.done) {
                            Text(tr("已完成", "已完成", "Done"), fontSize = 11.sp, color = Color(0xFF2DD4BF))
                        } else {
                            OutlinedButton(onClick = {
                                store.pendingScheduleCheck = selectedDate to item.id
                                onGoCheck()
                            }) { Text(tr("去核验", "去核驗", "Verify"), fontSize = 11.sp) }
                        }
                    }
                }
            }
        }

        // 仅在已上锁时显示 Boss 立绘卡片（未上锁时不显示待机预览）
        val fogActive = store.isFogActive()
        val xrayActive = store.isXrayActive()
        val xraySec = ((store.xrayUntilMs - store.nowTickMs) / 1000L).coerceAtLeast(1L)
        val isFrozen = store.isFrozenActive()
        val freezeMinsLeft = if (isFrozen && s != null) ((s.frozenUntilMs - store.nowTickMs) / 60_000L).coerceAtLeast(1L) else 0L

        if (s != null) {
            Spacer(Modifier.height(12.dp))
            val hpPct = if (fogActive) 0.5f else (s.bossHpCurrent.toFloat() / s.bossHpMax.coerceAtLeast(1)).coerceIn(0f, 1f)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(186.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(Color(0xFF0B101D))
                    .border(1.dp, theme.accent.copy(alpha = 0.5f), RoundedCornerShape(20.dp))
                    .clickable { onOpenBossDetail() },
            ) {
                Image(
                    painter = painterResource(id = bossDrawableRes(s.bossId)),
                    contentDescription = s.bossName,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(Color(0x140B101D), Color(0x850B101D), Color(0xF20B101D))
                            )
                        )
                )
                Column(modifier = Modifier.align(Alignment.BottomStart).fillMaxWidth().padding(16.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(
                            if (s.mode == LockMode.ENDLESS) "无尽 · 第 ${s.floor ?: 1} 层" else s.mode.label,
                            fontSize = 11.sp,
                            color = theme.accent,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            if (fogActive) "迷雾中 · 血量 ???" else if (xrayActive) "透视中 ${xraySec}s ›" else "点击查看详情 ›",
                            fontSize = 11.sp,
                            color = if (xrayActive) Color(0xFF2DD4BF) else Color(0xFFCBD5E1),
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    val enemyInfo = GameCatalog.findEnemy(s.bossId)
                    val roleTag = if (enemyInfo.isMob) "小怪" else "Boss"
                    Text("[$roleTag] ${s.bossName}", fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, color = Color.White)
                    Spacer(Modifier.height(8.dp))
                    LinearProgressIndicator(
                        progress = { hpPct },
                        modifier = Modifier.fillMaxWidth().height(8.dp).clip(CircleShape),
                        color = if (fogActive) Color(0xFF64748B) else theme.accent,
                        trackColor = Color(0x26FFFFFF),
                    )
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        // 极简「我的时间锁」卡片（首页不显示最大锁时间）
        val lockCardGrad = if (isFrozen) {
            listOf(Color(0xFF1D4ED8), Color(0xFF38BDF8), Color(0xFFBAE6FD))
        } else {
            listOf(theme.lockGrad1, theme.lockGrad2)
        }
        val displayedLockedText = when {
            s == null -> tr("新建锁局", "新建鎖局", "New Lock Session")
            fogActive -> tr("???（迷雾中）", "???（迷霧中）", "??? (Fog)")
            xrayActive -> "$lockedText · ${tr("透视", "透視", "X-Ray")} ${xraySec}s"
            else -> lockedText
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(Brush.linearGradient(lockCardGrad))
                .then(
                    if (isFrozen) Modifier.border(1.5.dp, Color(0xFF7DD3FC), RoundedCornerShape(20.dp))
                    else Modifier
                )
                .clickable { onOpenLockOrSetup() }
                .padding(16.dp),
        ) {
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(s?.wardenMode?.localizedLabel(lang) ?: tr("未上锁", "未上鎖", "Unlocked"), fontSize = 11.sp, color = Color.White.copy(alpha = 0.9f))
                    if (isFrozen) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(Color(0x550F172A))
                                .padding(horizontal = 8.dp, vertical = 3.dp),
                        ) {
                            Icon(Icons.Default.AcUnit, contentDescription = "已冻结", tint = Color(0xFFE0F2FE), modifier = Modifier.size(13.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(tr("已冻结 · 剩余 ${freezeMinsLeft}m", "已凍結 · 剩餘 ${freezeMinsLeft}m", "Frozen · ${freezeMinsLeft}m left"), fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Color(0xFFE0F2FE))
                        }
                    } else {
                        Text(store.lockState.localizedLabel(lang), fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color.White)
                    }
                }
                Spacer(Modifier.height(10.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Bottom) {
                    Column {
                        Text(
                            when {
                                s == null -> tr("点击配置并启动时间锁", "點擊配置並啟動時間鎖", "Tap to configure & start lock")
                                isFrozen -> tr("极寒冻结生效中 · 自然掉血暂停", "極寒凍結生效中 · 自然掉血暫停", "Frozen · Natural decay paused")
                                else -> tr("已锁定", "已鎖定", "Locked")
                            },
                            fontSize = 12.sp,
                            color = Color.White.copy(alpha = 0.9f),
                        )
                        Text(displayedLockedText, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold, color = Color.White)
                    }
                    Text(
                        if (s != null) tr("详情与开锁 ›", "詳情與開鎖 ›", "Details & Unlock ›")
                        else tr("去建房 ›", "去建房 ›", "Setup ›"),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                    )
                }
            }
        }
    }
}

@Composable
fun SetupScreen(
    store: AppStateStore,
    ble: RealBleLockController,
    previewBossId: String,
    onSelectPreviewBoss: (String) -> Unit,
    onBack: () -> Unit,
    onLocked: () -> Unit,
) {
    var mode by remember { mutableStateOf(LockMode.SOLO) }
    var years by remember { mutableIntStateOf(0) }
    var days by remember { mutableIntStateOf(1) }
    var hours by remember { mutableIntStateOf(0) }
    var minutes by remember { mutableIntStateOf(0) }
    var maxLockHoursStr by remember { mutableStateOf("0") }
    var bossSelection by remember { mutableStateOf(previewBossId) }
    var wardenMode by remember { mutableStateOf(WardenMode.SYSTEM) }
    var allowAiUnlock by remember { mutableStateOf(false) }
    var remoteAllowTime by remember { mutableStateOf(true) }
    var remoteAllowFreeze by remember { mutableStateOf(true) }
    var remoteAllowUnlock by remember { mutableStateOf(true) }
    var remoteMaxAddStr by remember { mutableStateOf("240") }
    var fogEnabled by remember { mutableStateOf(false) }

    val lang = LocalAppLanguage.current
    val mac by ble.connectedMac.collectAsState()
    val seed4 = remember(mac) { UnlockCodeUtil.generateRandomSeed4() }
    val unlockCode16 = remember(mac, seed4) { UnlockCodeUtil.derive16(mac, seed4) }

    val totalMins = (years * 525600L + days * 1440L + hours * 60L + minutes).coerceAtLeast(5L)
    val totalHp = ((totalMins / 60.0) * 200).toLong().coerceAtLeast(20L)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
            .padding(bottom = 28.dp),
    ) {
        SubpageTopBar(tr("新建锁局", "新建鎖局", "New Lock Session"), onBack)

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            LockMode.entries.forEach { m ->
                val sel = m == mode
                Button(
                    onClick = { mode = m },
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (sel) MaterialTheme.colorScheme.primary else Color(0xFF1D2842),
                        contentColor = Color.White,
                    ),
                ) { Text(m.localizedLabel(lang), fontSize = 12.sp, color = Color.White) }
            }
        }

        Spacer(Modifier.height(12.dp))

        if (mode == LockMode.ENDLESS) {
            Surface(shape = RoundedCornerShape(16.dp), color = Color(0xFF1E1B4B), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text("永久无尽模式（无基准时间 / 无最大锁时间）", fontWeight = FontWeight.Bold, color = Color.White)
                    Text("仅可通过 30:1 限时释放券、低电维护或 16 位解锁码开启。", fontSize = 12.sp, color = Color(0xFFC7D2FE))
                }
            }
        } else {
            Text("自由选时（上下滑动滚轮选择 年 / 天 / 时 / 分）", fontSize = 12.sp, color = Color(0xFF94A3B8))
            Spacer(Modifier.height(6.dp))

            // 真正可滑动的闹钟式四列滚轮选择器
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color(0xFF0B101D))
                    .border(1.dp, Color(0xFF26324D), RoundedCornerShape(16.dp))
                    .padding(horizontal = 6.dp, vertical = 6.dp),
            ) {
                Box(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .fillMaxWidth()
                        .height(36.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f))
                        .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f), RoundedCornerShape(10.dp)),
                )
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    WheelPickerColumn("年", 99, years, { years = it }, Modifier.weight(1f))
                    WheelPickerColumn("天", 364, days, { days = it }, Modifier.weight(1f))
                    WheelPickerColumn("时", 23, hours, { hours = it }, Modifier.weight(1f))
                    WheelPickerColumn("分", 59, minutes, { minutes = it }, Modifier.weight(1f))
                }
            }

            Spacer(Modifier.height(8.dp))
            Text(
                "${tr("基准", "基準", "Base")}: ${formatMinutesTextLocalized(totalMins, lang)} | ${tr("纯挂机", "純掛機", "Idle")}: ${formatMinutesTextLocalized(totalHp, lang)} | ${tr("积极自律", "積極自律", "Active")}: ${formatMinutesTextLocalized((totalHp * 60) / 268, lang)}",
                fontSize = 11.sp,
                color = Color(0xFF2DD4BF),
            )
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = maxLockHoursStr,
                onValueChange = { maxLockHoursStr = it.filter { c -> c.isDigit() } },
                label = { Text("最大锁时间（小时，0 表示无上限叠加）", color = Color(0xFF94A3B8)) },
                colors = OutlinedTextFieldDefaults.colors(focusedTextColor = Color.White, unfocusedTextColor = Color.White),
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
            )
        }

        Spacer(Modifier.height(12.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            val selEnemy = if (bossSelection == "RANDOM") null else GameCatalog.findEnemy(bossSelection)
            Text(
                "选择挑战目标: ${if (selEnemy == null) "随机选取" else "${if (selEnemy.isMob) "小怪" else "Boss"} · ${selEnemy.name}"}",
                fontWeight = FontWeight.Bold,
                color = Color.White,
            )
            OutlinedButton(onClick = {
                val pool = if (mode != LockMode.ENDLESS && totalMins < 24 * 60L) GameCatalog.mobs else GameCatalog.allEnemies
                val rnd = pool.random()
                bossSelection = rnd.id
                onSelectPreviewBoss(rnd.id)
            }) { Text("随机") }
        }
        Spacer(Modifier.height(6.dp))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(GameCatalog.allEnemies) { b ->
                val sel = bossSelection == b.id
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (sel) b.theme.accent else Color(0xFF161F33),
                    modifier = Modifier.clickable {
                        bossSelection = b.id
                        onSelectPreviewBoss(b.id)
                    },
                ) {
                    Text(
                        "${if (b.isMob) "小怪" else "Boss"} · ${b.name}",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    )
                }
            }
        }

        Spacer(Modifier.height(10.dp))
        Text("监管模式选择", fontWeight = FontWeight.Bold, color = Color.White)
        Spacer(Modifier.height(6.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            WardenMode.entries.forEach { wm ->
                val sel = wm == wardenMode
                Button(
                    onClick = { wardenMode = wm },
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (sel) MaterialTheme.colorScheme.primary else Color(0xFF1D2842),
                        contentColor = Color.White,
                    ),
                ) { Text(wm.label, fontSize = 11.sp, color = Color.White) }
            }
        }

        when (wardenMode) {
            WardenMode.SYSTEM -> {
                Text("纯本地规则引擎运行，无外部干预。", fontSize = 11.sp, color = Color(0xFF94A3B8), modifier = Modifier.padding(vertical = 6.dp))
            }
            WardenMode.AI -> {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = allowAiUnlock, onCheckedChange = { allowAiUnlock = it })
                    Text("允许 AI 监管在对话中直接开锁", fontSize = 12.sp, color = Color.White)
                }
            }
            WardenMode.REMOTE -> {
                Column(modifier = Modifier.padding(vertical = 6.dp)) {
                    Text("远程控制权限白名单（建房后锁定不可改）：", fontSize = 11.sp, color = Color(0xFF94A3B8))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = remoteAllowTime, onCheckedChange = { remoteAllowTime = it })
                        Text("允许远程加时/减时", fontSize = 12.sp, color = Color.White)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = remoteAllowFreeze, onCheckedChange = { remoteAllowFreeze = it })
                        Text("允许远程冻结/解冻", fontSize = 12.sp, color = Color.White)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = remoteAllowUnlock, onCheckedChange = { remoteAllowUnlock = it })
                        Text("允许远程批准放风/直接开锁", fontSize = 12.sp, color = Color.White)
                    }
                    OutlinedTextField(
                        value = remoteMaxAddStr,
                        onValueChange = { remoteMaxAddStr = it.filter { c -> c.isDigit() } },
                        label = { Text("单次远程最大加时（分钟，0 表示不设上限）", color = Color(0xFF94A3B8)) },
                        colors = OutlinedTextFieldDefaults.colors(focusedTextColor = Color.White, unfocusedTextColor = Color.White),
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                    )
                }
            }
        }

        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
            Checkbox(checked = fogEnabled, onCheckedChange = { fogEnabled = it })
            Text("开启迷雾模式（开锁前不可取消；隐藏已锁/剩余时间与 Boss 血量，需 5 秒透视卡查看）", fontSize = 12.sp, color = Color(0xFFE2E8F0))
        }

        Surface(shape = RoundedCornerShape(14.dp), color = Color(0xFF0B101D), modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(12.dp)) {
                Text("16 位解锁码（直接上锁无需二次确认）：", fontSize = 11.sp, color = Color(0xFF94A3B8))
                Text(UnlockCodeUtil.format(unlockCode16), fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, color = Color(0xFF2DD4BF))
            }
        }

        Spacer(Modifier.height(14.dp))
        Button(
            onClick = {
                store.startLock(
                    mode = mode,
                    totalMinutes = totalMins,
                    maxLockHours = maxLockHoursStr.toLongOrNull() ?: 0L,
                    bossIdOrRandom = bossSelection,
                    wardenMode = wardenMode,
                    allowAiUnlock = allowAiUnlock,
                    remotePermissions = RemotePermissions(
                        allowTimeAdjust = remoteAllowTime,
                        allowFreeze = remoteAllowFreeze,
                        allowUnlock = remoteAllowUnlock,
                        dailyMaxAddMinutes = (remoteMaxAddStr.toIntOrNull() ?: 0).coerceAtLeast(0),
                    ),
                    unlockCode16 = unlockCode16,
                    fogEnabled = fogEnabled,
                    onSuccess = onLocked,
                )
            },
            enabled = store.lockState != LockLifecycleState.VERIFYING_LOCK,
            modifier = Modifier.fillMaxWidth().height(48.dp),
        ) {
            Text(
                if (store.lockState == LockLifecycleState.VERIFYING_LOCK) tr("正在驱动 BLE 闭锁...", "正在驅動 BLE 閉鎖...", "Locking via BLE...")
                else tr("立即驱动 BLE 上锁", "立即驅動 BLE 上鎖", "Lock via BLE Now"),
                fontWeight = FontWeight.Bold,
                color = Color.White,
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun WheelPickerColumn(
    unit: String,
    maxVal: Int,
    selectedValue: Int,
    onValueSelected: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val itemHeight = 36.dp
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = selectedValue.coerceIn(0, maxVal))
    val snapFling = rememberSnapFlingBehavior(lazyListState = listState)
    val scope = rememberCoroutineScope()

    val centerIndex by remember {
        derivedStateOf {
            val layoutInfo = listState.layoutInfo
            val visible = layoutInfo.visibleItemsInfo
            if (visible.isEmpty()) {
                selectedValue.coerceIn(0, maxVal)
            } else {
                val viewportCenter = (layoutInfo.viewportStartOffset + layoutInfo.viewportEndOffset) / 2
                visible.minByOrNull { kotlin.math.abs((it.offset + it.size / 2) - viewportCenter) }
                    ?.index?.coerceIn(0, maxVal) ?: selectedValue.coerceIn(0, maxVal)
            }
        }
    }

    LaunchedEffect(listState.isScrollInProgress) {
        if (!listState.isScrollInProgress) {
            onValueSelected(centerIndex)
        }
    }

    LazyColumn(
        state = listState,
        flingBehavior = snapFling,
        contentPadding = PaddingValues(vertical = 36.dp),
        modifier = modifier.height(108.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        items(maxVal + 1) { index ->
            val isSel = index == centerIndex
            Box(
                modifier = Modifier
                    .height(itemHeight)
                    .fillMaxWidth()
                    .clickable {
                        onValueSelected(index)
                        scope.launch { listState.animateScrollToItem(index) }
                    },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "${index.toString().padStart(2, '0')}$unit",
                    fontSize = if (isSel) 15.sp else 12.sp,
                    fontWeight = if (isSel) FontWeight.ExtraBold else FontWeight.Normal,
                    color = if (isSel) Color.White else Color(0xFF64748B),
                )
            }
        }
    }
}

@Composable
fun BossDetailScreen(store: AppStateStore, previewBossId: String, onBack: () -> Unit) {
    val s = store.session
    val boss = GameCatalog.findEnemy(s?.bossId ?: previewBossId)
    Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 28.dp)) {
        SubpageTopBar(if (boss.isMob) "小怪详细信息" else "Boss 详细信息", onBack)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(190.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(Color(0xFF0B101D)),
        ) {
            Image(
                painter = painterResource(id = bossDrawableRes(boss.id)),
                contentDescription = boss.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xE60B101D)))),
            )
            Column(modifier = Modifier.align(Alignment.BottomStart).padding(16.dp)) {
                Text(
                    "${if (boss.isMob) "[小怪]" else "[Boss]"} ${boss.name}",
                    fontSize = 22.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color.White,
                )
                val hpLabel = if (s != null && store.isFogActive()) {
                    "当前血量: ???（迷雾中）"
                } else {
                    "当前血量: ${s?.bossHpCurrent ?: boss.refHp} / ${s?.bossHpMax ?: boss.refHp}"
                }
                Text(hpLabel, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
            }
        }
        Spacer(Modifier.height(12.dp))
        Surface(shape = RoundedCornerShape(18.dp), color = Color(0xFF161F33), modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text("弱点：${boss.weakness}", fontSize = 12.sp, color = Color(0xFF94A3B8))
                if (boss.hasActiveMechanic) {
                    if (boss.mechanic.isNotBlank()) Text("机制：${boss.mechanic}", fontSize = 12.sp, color = Color(0xFF94A3B8))
                    if (boss.phaseSkill.isNotBlank()) Text("阶段技能：${boss.phaseSkill}", fontSize = 12.sp, color = Color(0xFF94A3B8))
                } else {
                    Text(
                        "类型：${if (boss.isMob) "小怪" else "首领"} · 纯血量挑战（无额外特殊机制）",
                        fontSize = 12.sp,
                        color = Color(0xFF94A3B8),
                    )
                }
                Text("击败奖励：荣誉点 +${boss.rewardHonor} · 称号「${boss.titleReward}」", fontSize = 12.sp, color = Color(0xFF2DD4BF))
            }
        }
    }
}

@Composable
fun LockDetailScreen(store: AppStateStore, ble: RealBleLockController, onBack: () -> Unit) {
    val s = store.session ?: return
    val lang = LocalAppLanguage.current
    val battery by ble.batteryLevel.collectAsState()
    var unlockCodeInput by remember { mutableStateOf("") }
    val clipboard = LocalClipboardManager.current

    Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 28.dp)) {
        SubpageTopBar(tr("时间锁详情", "時間鎖詳情", "Lock Details"), onBack)
        val fogActive = store.isFogActive()
        val xrayActive = store.isXrayActive()
        val isFrozen = store.isFrozenActive()
        val freezeMinsLeft = if (isFrozen) ((s.frozenUntilMs - store.nowTickMs) / 60_000L).coerceAtLeast(1L) else 0L
        val lockedText = if (fogActive) "???（迷雾中）" else formatMinutesTextLocalized(store.clockAnchor.accumulatedLockedMs / 60_000L, lang)
        val maxText = if (fogActive) "???（迷雾中）" else s.maxLockMs?.let { formatMinutesTextLocalized(it / 60_000L, lang) } ?: tr("0（无上限叠加）", "0（無上限疊加）", "0 (Unlimited)")
        val remText = if (fogActive) "???（迷雾中）" else formatMinutesTextLocalized(s.bossHpCurrent.toLong(), lang)

        Surface(shape = RoundedCornerShape(18.dp), color = Color(0xFF161F33), modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text("${tr("状态", "狀態", "Status")}：${store.lockState.localizedLabel(lang)} · ${s.wardenMode.localizedLabel(lang)}", fontWeight = FontWeight.Bold, color = Color.White)
                if (store.lockState == LockLifecycleState.TEMP_UNLOCKED && s.tempUnlockUntilMs > 0L) {
                    val tempRemMins = ((s.tempUnlockUntilMs - store.nowTickMs) / 60_000L).coerceAtLeast(0L)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        tr("临时放风剩余：$tempRemMins 分钟", "臨時放風剩餘：$tempRemMins 分鐘", "Temp break remaining: ${tempRemMins}m"),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFFFBBF24),
                    )
                }
                if (s.fogEnabled) {
                    Spacer(Modifier.height(4.dp))
                    Text("迷雾模式：已开启（开锁前不可取消）", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color(0xFFA5B4FC))
                }
                if (isFrozen) {
                    Spacer(Modifier.height(4.dp))
                    Text("极寒冻结生效中 · 剩余 ${freezeMinsLeft} 分钟（自然掉血已暂停）", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color(0xFF7DD3FC))
                }
                if (xrayActive) {
                    val xraySec = ((store.xrayUntilMs - store.nowTickMs) / 1000L).coerceAtLeast(1L)
                    Spacer(Modifier.height(4.dp))
                    Text("透视卡生效中 · 剩余 ${xraySec} 秒", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color(0xFF2DD4BF))
                }
                Spacer(Modifier.height(4.dp))
                Text("已锁时长：$lockedText", fontSize = 18.sp, fontWeight = FontWeight.ExtraBold, color = Color.White)
                Text("预计剩余时长：$remText", fontSize = 12.sp, color = Color(0xFFCBD5E1))
                Text("最大锁时间：$maxText", fontSize = 12.sp, color = Color(0xFF94A3B8))
                Text("解锁码提示：${s.recoveryHint}", fontSize = 12.sp, color = Color(0xFF94A3B8))
            }
        }
        if (s.wardenMode == WardenMode.REMOTE) {
            Spacer(Modifier.height(10.dp))
            val shareUrl = store.buildRemoteShareUrl()
            Surface(shape = RoundedCornerShape(16.dp), color = Color(0xFF1E1B4B), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text("远程控制授权信息（发给对方即可控制）", fontWeight = FontWeight.Bold, color = Color.White)
                    Text(shareUrl, fontSize = 11.sp, color = Color(0xFF38BDF8), modifier = Modifier.padding(vertical = 4.dp))
                    Button(onClick = {
                        clipboard.setText(AnnotatedString(shareUrl))
                        store.showToast("已复制远程控制链接")
                    }) { Text("复制远程控制链接") }
                }
            }
        }
        if (store.loanActive) {
            Spacer(Modifier.height(10.dp))
            Surface(shape = RoundedCornerShape(16.dp), color = Color(0xFF3B1219), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(
                        tr("黑市高利贷未还（需还 450 金币才可通关）", "黑市高利貸未還（需還 450 金幣才可通關）", "Loan Unpaid (450 coins required to unlock)"),
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFFFCA5A5),
                        fontSize = 13.sp,
                    )
                    Spacer(Modifier.height(6.dp))
                    Button(
                        onClick = { store.repayLoan() },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFEF4444)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(tr("立即还款 450 金币（当前 ${store.coins} 币）", "立即還款 450 金幣（目前 ${store.coins} 幣）", "Repay 450 Coins (Balance: ${store.coins})"))
                    }
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = { store.executeUnlock("NORMAL") },
                enabled = store.lockState == LockLifecycleState.UNLOCKABLE,
                modifier = Modifier.weight(1f),
            ) { Text(tr("正常通关开锁", "正常通關開鎖", "Unlock")) }
            if (store.lockState == LockLifecycleState.TEMP_UNLOCKED) {
                Button(onClick = { store.relockFromTemp() }, modifier = Modifier.weight(1f)) { Text(tr("归队上锁", "歸隊上鎖", "Re-lock")) }
            }
        }
        if (battery != null && battery!! < 15) {
            Spacer(Modifier.height(8.dp))
            Button(onClick = { store.executeUnlock("LOW_BATTERY") }, modifier = Modifier.fillMaxWidth()) {
                Text("低电维护开锁 10m (当前 ${battery}%)")
            }
        }
        Spacer(Modifier.height(12.dp))
        OutlinedTextField(
            value = unlockCodeInput,
            onValueChange = { unlockCodeInput = it },
            label = { Text("输入 16 位解锁码应急强开", color = Color(0xFF94A3B8)) },
            colors = OutlinedTextFieldDefaults.colors(focusedTextColor = Color.White, unfocusedTextColor = Color.White),
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
        )
        Spacer(Modifier.height(6.dp))
        Button(
            onClick = { store.executeUnlock("ORPHAN_RECOVERY", unlockCodeInput) },
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626)),
            modifier = Modifier.fillMaxWidth(),
        ) { Text("解锁码强开") }
    }
}
