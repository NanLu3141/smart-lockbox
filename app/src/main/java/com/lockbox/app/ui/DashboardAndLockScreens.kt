package com.lockbox.app.ui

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lockbox.app.ble.RealBleLockController
import com.lockbox.app.core.BossTemplate
import com.lockbox.app.core.BossThemePalette
import com.lockbox.app.core.GameCatalog
import com.lockbox.app.core.LockLifecycleState
import com.lockbox.app.core.LockMode
import com.lockbox.app.core.UnlockCodeUtil
import com.lockbox.app.core.formatMinutesText
import com.lockbox.app.data.AppStateStore
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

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
    var selectedDate by remember { mutableStateOf(store.todayDateKey()) }
    var showAddSchedule by remember { mutableStateOf(false) }
    var newScheduleText by remember { mutableStateOf("") }

    val bossName = s?.bossName ?: previewBoss.name
    val hpCur = s?.bossHpCurrent ?: previewBoss.refHp
    val hpMax = s?.bossHpMax ?: previewBoss.refHp
    val hpPct = (hpCur.toFloat() / hpMax.coerceAtLeast(1)).coerceIn(0f, 1f)
    val lockedText = formatMinutesText(store.clockAnchor.accumulatedLockedMs / 60_000L)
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
                Text(store.userName, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold)
                Text("早上好，愿你今天顺利", fontSize = 12.sp, color = Color(0xFF8B9BB8))
            }
            Surface(shape = RoundedCornerShape(999.dp), color = Color(0xFF161F33)) {
                Text("${store.coins} 金币", fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp))
            }
        }

        Spacer(Modifier.height(12.dp))

        // 7日可点击日历条
        val nowMs = System.currentTimeMillis()
        val fmtKey = remember { SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()) }
        val fmtDay = remember { SimpleDateFormat("d", Locale.getDefault()) }
        val fmtWeek = remember { SimpleDateFormat("EE", Locale.ENGLISH) }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            for (offset in -3..3) {
                val d = Date(nowMs + offset * 86_400_000L)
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
                    Text(fmtWeek.format(d).take(2), fontSize = 10.sp, color = Color(0xFF8B9BB8))
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        // 当日任务与日程
        Surface(shape = RoundedCornerShape(18.dp), color = Color(0xFF161F33), modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(12.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("$selectedDate 日程 (${daySchedules.count { it.done }}/${daySchedules.size})", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    TextButton(onClick = { showAddSchedule = !showAddSchedule }) { Text("+ 添加日程") }
                }
                if (showAddSchedule) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = newScheduleText,
                            onValueChange = { newScheduleText = it },
                            placeholder = { Text("输入日程内容") },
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
                        }) { Text("保存") }
                    }
                }
                daySchedules.forEach { item ->
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(item.title, fontSize = 12.sp, color = if (item.done) Color(0xFF8B9BB8) else Color.White)
                        if (item.done) {
                            Text("已完成", fontSize = 11.sp, color = Color(0xFF2DD4BF))
                        } else {
                            OutlinedButton(onClick = onGoCheck) { Text("去核验", fontSize = 11.sp) }
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        // 极简 Boss 立绘卡片（点击进详情）
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(160.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(Brush.linearGradient(listOf(theme.bgTint, Color(0xFF0B101D))))
                .border(1.dp, theme.accent.copy(alpha = 0.5f), RoundedCornerShape(20.dp))
                .clickable { onOpenBossDetail() }
                .padding(16.dp),
        ) {
            Column(modifier = Modifier.align(Alignment.BottomStart).fillMaxWidth()) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(s?.mode?.label ?: "待机预览", fontSize = 11.sp, color = theme.accent, fontWeight = FontWeight.Bold)
                    Text("点击查看详情 ›", fontSize = 11.sp, color = Color(0xFF8B9BB8))
                }
                Spacer(Modifier.height(4.dp))
                Text(bossName, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold)
                Spacer(Modifier.height(8.dp))
                LinearProgressIndicator(
                    progress = { hpPct },
                    modifier = Modifier.fillMaxWidth().height(8.dp).clip(CircleShape),
                    color = theme.accent,
                    trackColor = Color(0x26FFFFFF),
                )
            }
        }

        Spacer(Modifier.height(12.dp))

        // 极简「我的时间锁」卡片（首页不显示最大锁时间）
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(Brush.linearGradient(listOf(theme.lockGrad1, theme.lockGrad2)))
                .clickable { onOpenLockOrSetup() }
                .padding(16.dp),
        ) {
            Column {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(if (s != null) "AI 监管锁" else "未上锁", fontSize = 11.sp, color = Color.White.copy(alpha = 0.9f))
                    Text(store.lockState.name, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color.White)
                }
                Spacer(Modifier.height(10.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Bottom) {
                    Column {
                        Text(if (s != null) "已锁定" else "点击配置并启动时间锁", fontSize = 12.sp, color = Color.White.copy(alpha = 0.85f))
                        Text(if (s != null) lockedText else "新建锁局", fontSize = 22.sp, fontWeight = FontWeight.ExtraBold, color = Color.White)
                    }
                    Text(if (s != null) "详情与开锁 ›" else "去建房 ›", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color.White)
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
    var allowAiUnlock by remember { mutableStateOf(false) }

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
            .padding(bottom = 96.dp),
    ) {
        SubpageTopBar("新建锁局", onBack)

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            LockMode.entries.forEach { m ->
                val sel = m == mode
                Button(
                    onClick = { mode = m },
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (sel) MaterialTheme.colorScheme.primary else Color(0xFF1D2842)
                    ),
                ) { Text(m.label, fontSize = 12.sp) }
            }
        }

        Spacer(Modifier.height(12.dp))

        if (mode == LockMode.ENDLESS) {
            Surface(shape = RoundedCornerShape(16.dp), color = Color(0xFF1E1B4B), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text("永久无尽模式（无基准时间 / 无最大锁时间）", fontWeight = FontWeight.Bold)
                    Text("仅可通过 30:1 限时释放券、低电维护或 16 位解锁码开启。", fontSize = 12.sp, color = Color(0xFFC7D2FE))
                }
            }
        } else {
            Text("自由选时（年 0~99 / 天 0~364 / 时 0~23 / 分 0~59）", fontSize = 12.sp, color = Color(0xFF8B9BB8))
            Spacer(Modifier.height(6.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                DurationStepper("年", years, 0..99, { years = it }, Modifier.weight(1f))
                DurationStepper("天", days, 0..364, { days = it }, Modifier.weight(1f))
                DurationStepper("时", hours, 0..23, { hours = it }, Modifier.weight(1f))
                DurationStepper("分", minutes, 0..59, { minutes = it }, Modifier.weight(1f))
            }
            Spacer(Modifier.height(8.dp))
            Text(
                "基准: ${formatMinutesText(totalMins)} | 纯挂机: ${formatMinutesText(totalHp)} | 积极自律: ${formatMinutesText((totalHp * 60) / 268)}",
                fontSize = 11.sp,
                color = Color(0xFF2DD4BF),
            )
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = maxLockHoursStr,
                onValueChange = { maxLockHoursStr = it.filter { c -> c.isDigit() } },
                label = { Text("最大锁时间（小时，0 表示无上限叠加）") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
            )
        }

        Spacer(Modifier.height(12.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("选择 Boss: ${if (bossSelection == "RANDOM") "随机选取" else GameCatalog.bosses.find { it.id == bossSelection }?.name ?: ""}", fontWeight = FontWeight.Bold)
            OutlinedButton(onClick = {
                val rnd = GameCatalog.bosses.random()
                bossSelection = rnd.id
                onSelectPreviewBoss(rnd.id)
            }) { Text("随机") }
        }
        Spacer(Modifier.height(6.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            GameCatalog.bosses.take(4).forEach { b ->
                OutlinedButton(
                    onClick = { bossSelection = b.id; onSelectPreviewBoss(b.id) },
                    modifier = Modifier.weight(1f),
                ) { Text(b.name.take(3), fontSize = 10.sp) }
            }
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(checked = allowAiUnlock, onCheckedChange = { allowAiUnlock = it })
            Text("允许 AI 监管在对话中直接开锁", fontSize = 12.sp)
        }

        Surface(shape = RoundedCornerShape(14.dp), color = Color(0xFF0B101D), modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(12.dp)) {
                Text("16 位解锁码（直接上锁无需二次确认）：", fontSize = 11.sp, color = Color(0xFF8B9BB8))
                Text(UnlockCodeUtil.format(unlockCode16), fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, color = Color(0xFF2DD4BF))
            }
        }

        Spacer(Modifier.height(12.dp))
        Button(
            onClick = {
                store.startLock(
                    mode = mode,
                    totalMinutes = totalMins,
                    maxLockHours = maxLockHoursStr.toLongOrNull() ?: 0L,
                    bossIdOrRandom = bossSelection,
                    allowAiUnlock = allowAiUnlock,
                    unlockCode16 = unlockCode16,
                )
                onLocked()
            },
            modifier = Modifier.fillMaxWidth(),
        ) { Text("立即驱动 BLE (01 00) 上锁") }
    }
}

@Composable
private fun DurationStepper(
    label: String,
    value: Int,
    range: IntRange,
    onChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(shape = RoundedCornerShape(12.dp), color = Color(0xFF161F33), modifier = modifier) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(6.dp)) {
            Text(label, fontSize = 10.sp, color = Color(0xFF8B9BB8))
            TextButton(onClick = { onChange(if (value >= range.last) range.first else value + 1) }) { Text("+") }
            Text(value.toString().padStart(2, '0'), fontWeight = FontWeight.ExtraBold, fontSize = 16.sp)
            TextButton(onClick = { onChange(if (value <= range.first) range.last else value - 1) }) { Text("-") }
        }
    }
}

@Composable
fun BossDetailScreen(store: AppStateStore, previewBossId: String, onBack: () -> Unit) {
    val s = store.session
    val boss = GameCatalog.bosses.find { it.id == (s?.bossId ?: previewBossId) } ?: GameCatalog.bosses.first()
    Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 96.dp)) {
        SubpageTopBar("Boss 详细信息", onBack)
        Surface(shape = RoundedCornerShape(18.dp), color = Color(0xFF161F33), modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(boss.name, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold)
                Spacer(Modifier.height(6.dp))
                Text("当前血量: ${s?.bossHpCurrent ?: boss.refHp} / ${s?.bossHpMax ?: boss.refHp}", color = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.height(8.dp))
                Text("弱点：${boss.weakness}", fontSize = 12.sp, color = Color(0xFF8B9BB8))
                Text("机制：${boss.mechanic}", fontSize = 12.sp, color = Color(0xFF8B9BB8))
                Text("阶段技能：${boss.phaseSkill}", fontSize = 12.sp, color = Color(0xFF8B9BB8))
                Text("击败奖励：荣誉点 +${boss.rewardHonor} · 称号「${boss.titleReward}」", fontSize = 12.sp, color = Color(0xFF2DD4BF))
            }
        }
    }
}

@Composable
fun LockDetailScreen(store: AppStateStore, ble: RealBleLockController, onBack: () -> Unit) {
    val s = store.session ?: return
    val battery by ble.batteryLevel.collectAsState()
    var unlockCodeInput by remember { mutableStateOf("") }

    Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 96.dp)) {
        SubpageTopBar("时间锁详情", onBack)
        Surface(shape = RoundedCornerShape(18.dp), color = Color(0xFF161F33), modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text("状态：${store.lockState.name}", fontWeight = FontWeight.Bold)
                Text("已锁时长：${formatMinutesText(store.clockAnchor.accumulatedLockedMs / 60_000L)}", fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
                Text("最大锁时间：${s.maxLockMs?.let { formatMinutesText(it / 60_000L) } ?: "0（无上限叠加）"}", fontSize = 12.sp, color = Color(0xFF8B9BB8))
                Text("解锁码提示：${s.recoveryHint} | AI 监管开锁：${if (s.allowAiUnlock) "已授权" else "未授权"}", fontSize = 12.sp, color = Color(0xFF8B9BB8))
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = { store.executeUnlock("NORMAL") },
                enabled = store.lockState == LockLifecycleState.UNLOCKABLE,
                modifier = Modifier.weight(1f),
            ) { Text("正常通关开锁 (01 06)") }
            if (store.lockState == LockLifecycleState.TEMP_UNLOCKED) {
                Button(onClick = { store.relockFromTemp() }, modifier = Modifier.weight(1f)) { Text("归队上锁 (01 00)") }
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
            label = { Text("输入 16 位解锁码应急强开") },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
        )
        Spacer(Modifier.height(6.dp))
        Button(
            onClick = { store.executeUnlock("ORPHAN_RECOVERY", unlockCodeInput) },
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626)),
            modifier = Modifier.fillMaxWidth(),
        ) { Text("解锁码强开 (01 06)") }
    }
}
