package com.lockbox.app.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import com.lockbox.app.ai.AiDecision
import com.lockbox.app.ai.AiWardenClient
import com.lockbox.app.ble.RealBleLockController
import androidx.compose.ui.graphics.Color
import com.lockbox.app.core.AiChatLog
import com.lockbox.app.core.AiPersona
import com.lockbox.app.core.AiWardenRecordTable
import com.lockbox.app.core.BossThemePalette
import com.lockbox.app.core.ClockAnchor
import com.lockbox.app.core.DiaryEntry
import com.lockbox.app.core.FateCard
import com.lockbox.app.core.GameCatalog
import com.lockbox.app.core.LockLifecycleState
import com.lockbox.app.core.LockMode
import com.lockbox.app.core.LockSession
import com.lockbox.app.core.MonotonicClockEngine
import com.lockbox.app.core.QteItem
import com.lockbox.app.core.RemotePermissions
import com.lockbox.app.core.ScheduleItem
import com.lockbox.app.core.UnlockCodeUtil
import com.lockbox.app.core.WardenMode
import com.lockbox.app.core.formatMinutesText
import com.lockbox.app.remote.RemoteCommand
import com.lockbox.app.remote.RemoteControlClient
import com.lockbox.app.remote.RemotePolicyGuard
import com.lockbox.app.service.LockboxKeepAliveService
import org.json.JSONArray
import org.json.JSONObject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class AppStateStore(
    private val context: Context,
    val ble: RealBleLockController,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val aiClient = AiWardenClient()
    private val remoteClient = RemoteControlClient()

    private val encryptedPrefs by lazy {
        val masterKey = MasterKey.Builder(context)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build()
        EncryptedSharedPreferences.create(
            context,
            "lockbox_secure_prefs",
            masterKey,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
        )
    }

    var lockState by mutableStateOf(LockLifecycleState.IDLE)
    var session by mutableStateOf<LockSession?>(null)
    var clockAnchor by mutableStateOf(ClockAnchor())

    var userName by mutableStateOf("自律行者")
    var userAvatarPath by mutableStateOf<String?>(null)
    var boundDeviceMac by mutableStateOf<String?>(null)
    var boundDeviceName by mutableStateOf<String?>(null)
    var equippedTitle by mutableStateOf("")
    var equippedFrame by mutableStateOf("")

    var coins by mutableIntStateOf(280)
    var freeShards by mutableIntStateOf(120)
    var honorPoints by mutableIntStateOf(0)
    var san by mutableIntStateOf(100)
    var comboMultiplier by mutableStateOf(1.0)
    var dailyFocusCount by mutableIntStateOf(0)
    var dailyTaskCount by mutableIntStateOf(0)
    var dailyBribeCount by mutableIntStateOf(0)
    var dailyAiRewardCount by mutableIntStateOf(0)
    var dailyAiRewardCoins by mutableIntStateOf(0)
    var lastAiRewardDate by mutableStateOf("")
    var aiRewardCooldownUntilMs by mutableStateOf(0L)
    var loanActive by mutableStateOf(false)
    var adrenalineUntilMs by mutableStateOf(0L)
    var adrenalineExtraEarned by mutableIntStateOf(0)
    var xrayUntilMs by mutableStateOf(0L)
    var speed15xUntilMs by mutableStateOf(0L)
    var nowTickMs by mutableStateOf(System.currentTimeMillis())
    val fateHistory = mutableStateListOf<String>()
    val rouletteHistory = mutableStateListOf<String>()

    var focusMinutesSetting by mutableIntStateOf(25)
    var strictAntiSwitch by mutableStateOf(true)
    val qteBank = mutableStateListOf<QteItem>().apply { addAll(GameCatalog.defaultQteBank) }
    val ownedHonorIds = mutableStateListOf<String>()
    val inventory = mutableStateMapOf<String, Int>()
    val schedules = mutableStateMapOf<String, List<ScheduleItem>>()
    var pendingScheduleCheck by mutableStateOf<Pair<String, String>?>(null)
    val diaryEntries = mutableStateListOf<DiaryEntry>()
    val auditLogs = mutableStateListOf<String>()

    var apiBaseUrl by mutableStateOf("")
    var apiModel by mutableStateOf("deepseek-chat")
    var apiKey by mutableStateOf("")
    var remoteRelayUrl by mutableStateOf("")
    var customThemeEnabled by mutableStateOf(false)
    var customAccentHex by mutableStateOf("#F43F5E")
    var customLockGrad1Hex by mutableStateOf("#2563EB")
    var customLockGrad2Hex by mutableStateOf("#0EA5E9")
    var customBgTintHex by mutableStateOf("#0D1322")
    val personas = mutableStateListOf<AiPersona>().apply { addAll(GameCatalog.presetPersonas) }
    var activePersonaId by mutableStateOf("preset_chaos")
    val aiLogs = mutableStateListOf(
        AiChatLog(
            isUser = false,
            text = "我是你的 AI 监管典狱长。离线状态下所有申请均无效，请先在「我的 → AI 设置」配置模型与 API Key。",
            sourceTag = "SYSTEM",
            timeText = nowTime(),
        )
    )
    var aiRecordTable by mutableStateOf(AiWardenRecordTable())
    val aiLongTermMemories = mutableStateListOf<String>()
    var aiOnlineState by mutableStateOf("UNCONFIGURED")
    var keepAliveEnabled by mutableStateOf(false)
    var shieldNextPenalty by mutableStateOf(false)

    var toastMessage by mutableStateOf<String?>(null)

    init {
        userName = encryptedPrefs.getString("user_name", "自律行者") ?: "自律行者"
        userAvatarPath = encryptedPrefs.getString("user_avatar_path", null)
        boundDeviceMac = encryptedPrefs.getString("bound_device_mac", null)
        boundDeviceName = encryptedPrefs.getString("bound_device_name", null)
        apiBaseUrl = encryptedPrefs.getString("api_base_url", "") ?: ""
        apiModel = encryptedPrefs.getString("api_model", "deepseek-chat") ?: "deepseek-chat"
        apiKey = encryptedPrefs.getString("api_key", "") ?: ""
        remoteRelayUrl = encryptedPrefs.getString("remote_relay_url", "") ?: ""
        customThemeEnabled = encryptedPrefs.getBoolean("custom_theme_enabled", false)
        customAccentHex = encryptedPrefs.getString("custom_accent_hex", "#F43F5E") ?: "#F43F5E"
        customLockGrad1Hex = encryptedPrefs.getString("custom_lock1_hex", "#2563EB") ?: "#2563EB"
        customLockGrad2Hex = encryptedPrefs.getString("custom_lock2_hex", "#0EA5E9") ?: "#0EA5E9"
        customBgTintHex = encryptedPrefs.getString("custom_bg_hex", "#0D1322") ?: "#0D1322"
        val today = todayDateKey()
        schedules[today] = listOf(
            ScheduleItem("sch_1", "完成 1 次防切出专注", 25, false)
        )
        restoreCoreState()
        restoreAiChatLogs()
        restoreLongTermMemories()
        restoreGameHistory()
        if (keepAliveEnabled) {
            try {
                LockboxKeepAliveService.start(context)
            } catch (_: Exception) {
            }
        }
        startClockTicker()
    }

    private fun startClockTicker() {
        scope.launch {
            var tickCount = 0
            while (true) {
                delay(1000)
                tickCount++
                nowTickMs = System.currentTimeMillis()
                val s = session ?: continue
                if (lockState == LockLifecycleState.LOCKED) {
                    val (updated, deltaMs) = MonotonicClockEngine.advance(context, clockAnchor)
                    clockAnchor = updated
                    val isFrozen = s.frozenUntilMs > nowTickMs
                    if (!isFrozen && deltaMs >= 60_000) {
                        val baseMins = (deltaMs / 60_000).toInt()
                        val mins = if (speed15xUntilMs > nowTickMs) ((baseMins * 1.5).toInt()).coerceAtLeast(baseMins + 1) else baseMins
                        val newHp = (s.bossHpCurrent - mins).coerceAtLeast(0)
                        session = s.copy(bossHpCurrent = newHp)
                    }
                    val currentBlock = clockAnchor.accumulatedLockedMs / 36_000_000L
                    val latestSession = session ?: s
                    if (currentBlock > latestSession.lastIdleCoinBlock) {
                        val blocksEarned = (currentBlock - latestSession.lastIdleCoinBlock).toInt()
                        val reward = blocksEarned * 100
                        coins += reward
                        session = latestSession.copy(lastIdleCoinBlock = currentBlock)
                        addAudit("挂机累计锁满 ${currentBlock * 10} 小时，自动发放 +$reward 金币")
                        showToast("锁满 ${currentBlock * 10}h！获得 +$reward 金币")
                    }
                    if (latestSession.maxLockMs != null && clockAnchor.accumulatedLockedMs >= latestSession.maxLockMs) {
                        lockState = LockLifecycleState.UNLOCKABLE
                        addAudit("触达最大锁时间，已开放开锁")
                    } else if (session?.bossHpCurrent == 0) {
                        handleBossDefeated()
                    }
                }
                if (tickCount % 5 == 0 && s.wardenMode == WardenMode.REMOTE && remoteRelayUrl.isNotBlank()) {
                    syncRemoteControl(s)
                }
                if (tickCount % 10 == 0) {
                    persistCoreState()
                }
            }
        }
    }

    private suspend fun syncRemoteControl(s: LockSession) {
        val roomId = s.remoteRoomId ?: return
        val token = s.remoteControlToken ?: return
        val payload = JSONObject().apply {
            put("userName", userName)
            put("lockState", lockState.name)
            put("bossName", s.bossName)
            put("bossHpCurrent", session?.bossHpCurrent ?: s.bossHpCurrent)
            put("bossHpMax", s.bossHpMax)
            put("lockedText", formatMinutesText(clockAnchor.accumulatedLockedMs / 60_000L))
            put("battery", ble.batteryLevel.value ?: -1)
            put("frozen", (session?.frozenUntilMs ?: 0L) > System.currentTimeMillis())
        }
        remoteClient.pushSessionState(remoteRelayUrl, roomId, token, payload)
        val cmds = remoteClient.pollPendingCommands(remoteRelayUrl, roomId, token)
        cmds.forEach { rawCmd ->
            val currentSession = session ?: return@forEach
            val safe = RemotePolicyGuard.filterAllowed(rawCmd, currentSession)
            if (safe == null) {
                addAudit("远程指令 [${rawCmd.action}] 被权限白名单拦截")
            } else {
                applyRemoteCommand(safe)
            }
        }
    }

    private fun applyRemoteCommand(cmd: RemoteCommand) {
        val s = session ?: return
        when (cmd.action) {
            "add_time" -> {
                val hp = ((cmd.minutes / 60.0) * 200).toInt().coerceAtLeast(1)
                session = s.copy(
                    bossHpCurrent = s.bossHpCurrent + hp,
                    bossHpMax = s.bossHpMax + hp,
                    baseHours = s.baseHours?.plus(cmd.minutes / 60.0),
                    totalBossRegenHp = s.totalBossRegenHp + hp,
                )
                addAudit("远程控制加时 ${cmd.minutes} 分钟 (+$hp HP)")
                showToast("远程控制已加时 ${cmd.minutes} 分钟")
            }
            "reduce_time" -> {
                val hp = ((cmd.minutes / 60.0) * 200).toInt()
                session = s.copy(bossHpCurrent = (s.bossHpCurrent - hp).coerceAtLeast(0))
                addAudit("远程控制减时 ${cmd.minutes} 分钟")
                if (session?.bossHpCurrent == 0) handleBossDefeated()
            }
            "freeze_lock" -> {
                session = s.copy(frozenUntilMs = System.currentTimeMillis() + cmd.minutes * 60_000L)
                addAudit("远程控制冻结 ${cmd.minutes} 分钟")
                showToast("远程控制已冻结计时")
            }
            "unfreeze_lock" -> {
                session = s.copy(frozenUntilMs = 0L)
                addAudit("远程控制解除冻结")
            }
            "approve_temp_unlock" -> executeUnlock("TEMP_BREAK")
            "unlock_now" -> executeUnlock("REMOTE_WARDEN_UNLOCK")
        }
    }

    fun saveUserProfile(name: String) {
        userName = name.trim().ifEmpty { "自律行者" }
        encryptedPrefs.edit().putString("user_name", userName).apply()
        showToast("个人名称已保存")
    }

    fun saveUserAvatarFromUri(uri: Uri) {
        scope.launch(Dispatchers.IO) {
            try {
                val input = context.contentResolver.openInputStream(uri) ?: return@launch
                val bmp = input.use { BitmapFactory.decodeStream(it) } ?: return@launch
                val side = minOf(bmp.width, bmp.height)
                val x = (bmp.width - side) / 2
                val y = (bmp.height - side) / 2
                val cropped = Bitmap.createBitmap(bmp, x, y, side, side)
                val scaled = Bitmap.createScaledBitmap(cropped, 160, 160, true)
                val outFile = File(context.filesDir, "user_avatar_${System.currentTimeMillis()}.jpg")
                FileOutputStream(outFile).use { fos ->
                    scaled.compress(Bitmap.CompressFormat.JPEG, 85, fos)
                }
                if (scaled != cropped) scaled.recycle()
                if (cropped != bmp) cropped.recycle()
                bmp.recycle()
                userAvatarPath?.let { oldPath ->
                    if (oldPath != outFile.absolutePath) {
                        try { File(oldPath).delete() } catch (_: Exception) { }
                    }
                }
                userAvatarPath = outFile.absolutePath
                encryptedPrefs.edit().putString("user_avatar_path", userAvatarPath).apply()
                showToast("头像已更新")
            } catch (_: Exception) {
                showToast("头像读取失败")
            }
        }
    }

    fun bindCurrentDevice(mac: String, name: String) {
        boundDeviceMac = mac
        boundDeviceName = name
        encryptedPrefs.edit()
            .putString("bound_device_mac", mac)
            .putString("bound_device_name", name)
            .apply()
        addAudit("已绑定蓝牙锁盒：$name ($mac)")
        showToast("设备已绑定，硬件测试入口已关闭")
    }

    fun unbindDevice() {
        if (lockState != LockLifecycleState.IDLE && lockState != LockLifecycleState.SETTLED) {
            showToast("锁局进行中禁止解除绑定")
            return
        }
        boundDeviceMac = null
        boundDeviceName = null
        encryptedPrefs.edit()
            .remove("bound_device_mac")
            .remove("bound_device_name")
            .apply()
        showToast("已解除设备绑定")
    }

    fun saveRemoteRelayUrl(url: String) {
        remoteRelayUrl = url.trim().trimEnd('/')
        encryptedPrefs.edit().putString("remote_relay_url", remoteRelayUrl).apply()
        showToast("远程中转地址已保存")
    }

    fun saveCustomTheme(enabled: Boolean, accent: String, lock1: String, lock2: String, bg: String) {
        customThemeEnabled = enabled
        customAccentHex = accent.trim().ifEmpty { "#F43F5E" }
        customLockGrad1Hex = lock1.trim().ifEmpty { "#2563EB" }
        customLockGrad2Hex = lock2.trim().ifEmpty { "#0EA5E9" }
        customBgTintHex = bg.trim().ifEmpty { "#0D1322" }
        encryptedPrefs.edit()
            .putBoolean("custom_theme_enabled", customThemeEnabled)
            .putString("custom_accent_hex", customAccentHex)
            .putString("custom_lock1_hex", customLockGrad1Hex)
            .putString("custom_lock2_hex", customLockGrad2Hex)
            .putString("custom_bg_hex", customBgTintHex)
            .apply()
        showToast("界面配色已保存")
    }

    fun resolveThemePalette(bossTheme: BossThemePalette): BossThemePalette {
        if (!customThemeEnabled) return bossTheme
        return BossThemePalette(
            accent = parseHexOrDefault(customAccentHex, bossTheme.accent),
            lockGrad1 = parseHexOrDefault(customLockGrad1Hex, bossTheme.lockGrad1),
            lockGrad2 = parseHexOrDefault(customLockGrad2Hex, bossTheme.lockGrad2),
            bgTint = parseHexOrDefault(customBgTintHex, bossTheme.bgTint),
        )
    }

    private fun parseHexOrDefault(hex: String, fallback: Color): Color {
        return try {
            val clean = if (hex.startsWith("#")) hex else "#$hex"
            Color(android.graphics.Color.parseColor(clean))
        } catch (_: Exception) {
            fallback
        }
    }

    fun buildRemoteShareUrl(): String {
        val s = session ?: return ""
        val room = s.remoteRoomId ?: return ""
        val token = s.remoteControlToken ?: return ""
        val base = remoteRelayUrl.trim().trimEnd('/')
        return if (base.isNotEmpty()) "$base/?room=$room&token=$token"
        else "房间号: $room | 口令: $token（请先在通用设置中填写远程中转地址）"
    }

    fun activePersona(): AiPersona = personas.find { it.personaId == activePersonaId } ?: personas.first()

    fun saveApiConfig(url: String, model: String, key: String) {
        apiBaseUrl = url.trim()
        apiModel = model.trim().ifEmpty { "deepseek-chat" }
        apiKey = key.trim()
        encryptedPrefs.edit()
            .putString("api_base_url", apiBaseUrl)
            .putString("api_model", apiModel)
            .putString("api_key", apiKey)
            .apply()
        showToast("API 与模型配置已加密保存")
    }

    fun testApiConfig(url: String, model: String, key: String, onResult: (Boolean, String) -> Unit) {
        scope.launch {
            val (ok, msg) = aiClient.testConnection(url, model, key)
            onResult(ok, msg)
        }
    }

    fun updatePersona(updated: AiPersona) {
        val idx = personas.indexOfFirst { it.personaId == updated.personaId }
        if (idx >= 0) personas[idx] = updated
        persistCoreState()
        showToast("AI 人设已保存")
    }

    fun cloneCurrentPersona() {
        val base = activePersona()
        val copy = base.copy(
            personaId = "custom_${System.currentTimeMillis()}",
            name = "${base.name}(自定义)",
            isPreset = false,
        )
        personas.add(copy)
        activePersonaId = copy.personaId
        persistCoreState()
        showToast("已克隆人设")
    }

    fun startLock(
        mode: LockMode,
        totalMinutes: Long,
        maxLockHours: Long,
        bossIdOrRandom: String,
        wardenMode: WardenMode,
        allowAiUnlock: Boolean,
        remotePermissions: RemotePermissions,
        unlockCode16: String,
        fogEnabled: Boolean = false,
    ) {
        scope.launch {
            lockState = LockLifecycleState.VERIFYING_LOCK
            val bleRes = ble.sendLock()
            if (bleRes.isFailure) {
                lockState = LockLifecycleState.IDLE
                showToast("BLE 闭锁失败：${bleRes.exceptionOrNull()?.message ?: "请先连接 KS-CB 设备"}")
                return@launch
            }
            val isEndless = mode == LockMode.ENDLESS
            val wasRandom = bossIdOrRandom == "RANDOM"
            val boss = if (wasRandom) {
                if (!isEndless && totalMinutes < 24 * 60L) GameCatalog.mobs.random()
                else GameCatalog.allEnemies.random()
            } else {
                GameCatalog.findEnemy(bossIdOrRandom)
            }
            val hpMax = if (isEndless) boss.refHp.coerceAtMost(144_000)
            else ((totalMinutes.coerceAtLeast(5) / 60.0) * 200).toInt().coerceAtLeast(20)

            val maxLockMs = if (!isEndless && maxLockHours > 0) maxLockHours * 3600_000L else null
            clockAnchor = ClockAnchor(bootCount = MonotonicClockEngine.currentBootCount(context))

            val roomId = if (wardenMode == WardenMode.REMOTE) UnlockCodeUtil.generateRandomSeed4() + UnlockCodeUtil.generateRandomSeed4() else null
            val token = if (wardenMode == WardenMode.REMOTE) UnlockCodeUtil.generateRandomSeed4() + UnlockCodeUtil.generateRandomSeed4() + UnlockCodeUtil.generateRandomSeed4() else null

            session = LockSession(
                sessionId = "SES_${System.currentTimeMillis()}",
                mode = mode,
                floor = if (isEndless) 1 else null,
                wasRandomBoss = wasRandom,
                bossId = boss.id,
                bossName = boss.name,
                bossWeakness = boss.weakness,
                bossWeaknessType = boss.weaknessType,
                bossWeaknessBonus = boss.weaknessBonus,
                bossHpMax = hpMax,
                bossHpCurrent = hpMax,
                baseHours = if (isEndless) null else totalMinutes / 60.0,
                maxLockMs = maxLockMs,
                allowAiUnlock = wardenMode == WardenMode.AI && allowAiUnlock,
                wardenMode = wardenMode,
                remoteRoomId = roomId,
                remoteControlToken = token,
                remotePermissions = remotePermissions,
                recoveryHint = UnlockCodeUtil.format(unlockCode16).take(4) + "-****",
                fogEnabled = fogEnabled,
            )
            lockState = LockLifecycleState.LOCKED
            aiRecordTable = AiWardenRecordTable()
            persistCoreState()
            addAudit("BLE 闭锁成功！模式=${wardenMode.label}, Boss=${boss.name}")
            showToast("已正式上锁")
        }
    }

    fun executeUnlock(reason: String, inputCode: String = "") {
        if (reason == "ORPHAN_RECOVERY" && !UnlockCodeUtil.verify(ble.connectedMac.value, inputCode)) {
            showToast("16 位解锁码校验失败")
            return
        }
        if (reason == "LOW_BATTERY" && (ble.batteryLevel.value ?: 100) >= 15) {
            showToast("当前电量 >= 15%，未满足低电维护条件")
            return
        }
        if (reason == "NORMAL" && lockState != LockLifecycleState.UNLOCKABLE) {
            showToast("当前尚未满足通关条件")
            return
        }

        scope.launch {
            val res = ble.sendUnlock()
            if (res.isFailure) {
                showToast("BLE 开锁失败：${res.exceptionOrNull()?.message}")
                return@launch
            }
            if (reason == "LOW_BATTERY" || reason == "TEMP_BREAK") {
                lockState = LockLifecycleState.TEMP_UNLOCKED
                addAudit("已开启临时放风")
                showToast("临时放风已开启")
            } else {
                val honorBonus = coins / 50
                honorPoints += honorBonus
                coins = 0
                lockState = LockLifecycleState.SETTLED
                session = null
                loanActive = false
                aiRecordTable = AiWardenRecordTable()
                for (i in diaryEntries.indices) {
                    diaryEntries[i] = diaryEntries[i].copy(sealed = false)
                }
                addAudit("开锁清算完成，+$honorBonus 荣誉点，时间胶囊日记已解封")
                persistCoreState()
                showToast("开锁成功！+$honorBonus 荣誉点")
            }
        }
    }

    fun relockFromTemp() {
        scope.launch {
            val res = ble.sendLock()
            if (res.isSuccess) {
                lockState = LockLifecycleState.LOCKED
                addAudit("归队闭锁成功")
                showToast("已归队上锁")
            } else {
                showToast("闭锁失败：${res.exceptionOrNull()?.message}")
            }
        }
    }

    private fun handleBossDefeated() {
        val s = session ?: return
        if (s.mode == LockMode.ENDLESS) {
            freeShards += 150
            coins += 200
            val nextBoss = GameCatalog.bosses.random()
            val nextHp = nextBoss.refHp.coerceAtMost(144_000)
            session = s.copy(
                floor = (s.floor ?: 1) + 1,
                bossId = nextBoss.id,
                bossName = nextBoss.name,
                bossWeakness = nextBoss.weakness,
                bossWeaknessType = nextBoss.weaknessType,
                bossWeaknessBonus = nextBoss.weaknessBonus,
                bossHpMax = nextHp,
                bossHpCurrent = nextHp,
                totalBossRegenHp = 0,
            )
            addAudit("无尽突破下一层！+150 自由碎片")
        } else if (loanActive) {
            addAudit("请先还清高利贷再解锁")
        } else {
            lockState = LockLifecycleState.UNLOCKABLE
            addAudit("Boss 已击败，可点击开锁")
        }
    }

    fun dealDamage(baseDmg: Int, slotType: String, label: String) {
        val s = session ?: return
        if (lockState != LockLifecycleState.LOCKED) return
        val bonus = if (s.bossWeaknessType == slotType) s.bossWeaknessBonus else 0.0
        val durationScale = if (s.baseHours != null && s.baseHours < 24.0) {
            (s.baseHours / 24.0).coerceIn(0.12, 1.0)
        } else 1.0
        var dmg = (baseDmg * durationScale * comboMultiplier * (1.0 + bonus)).toInt().coerceAtLeast(1)
        if (slotType != "ITEM" && s.baseHours != null && s.baseHours < 24.0) {
            val singleHitCap = (s.bossHpMax * 0.20).toInt().coerceAtLeast(10)
            dmg = dmg.coerceAtMost(singleHitCap)
        }
        val newHp = (s.bossHpCurrent - dmg).coerceAtLeast(0)
        session = s.copy(bossHpCurrent = newHp)
        addAudit("[$label] 造成 $dmg HP 伤害")
        if (newHp == 0) handleBossDefeated()
        persistCoreState()
    }

    fun isFrozenActive(): Boolean = (session?.frozenUntilMs ?: 0L) > nowTickMs

    fun isXrayActive(): Boolean = xrayUntilMs > nowTickMs

    fun isFogActive(): Boolean {
        val s = session ?: return false
        return s.fogEnabled && !isXrayActive()
    }

    fun activateXray5s() {
        nowTickMs = System.currentTimeMillis()
        xrayUntilMs = nowTickMs + 5_000L
        addAudit("使用 5 秒透视卡，迷雾暂时消散")
        showToast("透视开启 5 秒！")
    }

    fun clearFreeze() {
        val s = session ?: return
        session = s.copy(frozenUntilMs = 0L)
        addAudit("使用强制解冻剂，冰冻状态已解除")
        showToast("冰冻状态已强制解除！")
    }

    fun drawFateCard(): FateCard {
        val totalWeight = GameCatalog.fateDeck.sumOf { it.weight.coerceAtLeast(1) }
        var roll = (0 until totalWeight).random()
        var card = GameCatalog.fateDeck.last()
        for (c in GameCatalog.fateDeck) {
            roll -= c.weight.coerceAtLeast(1)
            if (roll < 0) {
                card = c
                break
            }
        }
        val now = System.currentTimeMillis()
        nowTickMs = now
        if (card.coinsDelta > 0) coins += card.coinsDelta
        val s = session
        if (s != null && card.hoursDelta < 0 && card.effect == "DIRECT_HP") {
            val dmg = ((-card.hoursDelta) * 200).toInt().coerceAtLeast(1)
            dealDamage(dmg, "ITEM", "命运抽卡·${card.name}")
        } else if (s != null && card.hoursDelta > 0 && card.effect == "DIRECT_HP") {
            val regen = (card.hoursDelta * 200).toInt().coerceAtLeast(1)
            applyBossRegen(regen, "命运抽卡·${card.name}")
        }
        when (card.effect) {
            "FREEZE_2H" -> {
                if (s != null) {
                    val base = maxOf(s.frozenUntilMs, now)
                    session = s.copy(frozenUntilMs = base + 2 * 3600_000L)
                }
                addAudit("抽取命运卡 [${card.name}]：锁已被冻结 2 小时")
                showToast("已抽到 ${card.name}：冻结 2 小时立即生效！")
            }
            "SPEED_1_5X" -> {
                speed15xUntilMs = now + 2 * 3600_000L
                addAudit("抽取命运卡 [${card.name}]：未来 2 小时自然掉血 1.5 倍")
                showToast("已抽到 ${card.name}：1.5x 加速生效！")
            }
            "CHAOS" -> {
                if ((0..1).random() == 0) {
                    coins += 120
                    addAudit("抽取命运卡 [${card.name}]：混沌赐福 +120 金币")
                    showToast("已抽到 混沌规则卡：混沌赐福 +120 金币！")
                } else {
                    if (s != null) applyBossRegen(150, "命运抽卡·混沌规则卡")
                    addAudit("抽取命运卡 [${card.name}]：混沌反噬，Boss 回血 150 HP")
                    showToast("已抽到 混沌规则卡：混沌反噬，Boss 回血 150 HP！")
                }
            }
            else -> {
                addAudit("抽取命运卡 [${card.name}] (${card.rarity})：${card.desc}")
                showToast("抽到 [${card.rarity}] ${card.name}")
            }
        }
        val entry = "[${nowTime()}] [${card.rarity}] ${card.name} · ${card.desc}"
        fateHistory.add(0, entry)
        while (fateHistory.size > 10) fateHistory.removeAt(fateHistory.lastIndex)
        persistGameHistory()
        return card
    }

    fun recordRouletteResult(summary: String) {
        val entry = "[${nowTime()}] $summary"
        rouletteHistory.add(0, entry)
        while (rouletteHistory.size > 10) rouletteHistory.removeAt(rouletteHistory.lastIndex)
        addAudit("贪婪轮盘：$summary")
        persistGameHistory()
    }

    fun awardCoins(base: Int, label: String) {
        var gain = base
        if (adrenalineUntilMs > System.currentTimeMillis()) {
            val capLeft = (150 - adrenalineExtraEarned).coerceAtLeast(0)
            val extra = (base * 0.5).toInt().coerceAtMost(capLeft)
            adrenalineExtraEarned += extra
            gain += extra
        }
        coins += gain
        addAudit("$label：+$gain 金币")
        persistCoreState()
    }

    fun sendToAi(message: String, bribeCoins: Int? = null, bribeGoal: String? = null, bribePlea: String? = null) {
        val detectedBribe = if (bribeCoins == null) {
            val intentRegex = Regex("(贿赂|行贿|上交|给你|孝敬|打赏|红包|进贡)")
            val amountRegex = Regex("(\\d{1,5})\\s*(?:个)?(?:金币|币)")
            if (intentRegex.containsMatchIn(message)) {
                amountRegex.find(message)?.groupValues?.getOrNull(1)?.toIntOrNull()?.takeIf { it > 0 }
            } else null
        } else null
        val effectiveBribe = bribeCoins ?: detectedBribe
        if (effectiveBribe != null && effectiveBribe > coins) {
            showToast("金币不足（当前 $coins 币），无法行贿 $effectiveBribe 币")
            return
        }
        val userText = if (bribeCoins != null) "[上交 $bribeCoins 金币] 诉求：$bribeGoal | $bribePlea" else message
        val historySnapshot = aiLogs.toList()
        val unlockKeywords = listOf("开锁", "解锁", "放风", "放我", "打开", "放出去", "解开", "提前结束")
        if (unlockKeywords.any { userText.contains(it) }) {
            aiRecordTable = aiRecordTable.copy(unlockRequestCount = aiRecordTable.unlockRequestCount + 1)
        }
        appendAiLog(AiChatLog(isUser = true, text = userText, sourceTag = "已发送", timeText = nowTime()))

        scope.launch {
            val dec = aiClient.requestDecision(
                baseUrl = apiBaseUrl,
                model = apiModel,
                apiKey = apiKey,
                persona = activePersona(),
                userName = userName,
                lockStateName = lockState.name,
                session = session,
                coins = coins,
                dailyBribeCount = dailyBribeCount,
                userMessage = message,
                bribeCoins = effectiveBribe,
                bribeGoal = bribeGoal ?: if (detectedBribe != null) "对话行贿" else null,
                bribePlea = bribePlea ?: if (detectedBribe != null) message else null,
                history = historySnapshot,
                recordTable = aiRecordTable,
                longTermMemories = aiLongTermMemories.toList(),
            )
            val cleanTag = if (dec.sourceTag == "LIVE_API") "在线" else "离线"
            appendAiLog(AiChatLog(isUser = false, text = dec.reply, sourceTag = cleanTag, timeText = nowTime()))
            aiOnlineState = if (dec.sourceTag == "LIVE_API") "ONLINE" else "OFFLINE"
            if (dec.intercepted && !dec.interceptReason.isNullOrBlank()) {
                appendAiLog(AiChatLog(isUser = false, text = "系统风控：${dec.interceptReason}", sourceTag = "EVENT", timeText = nowTime()))
            }
            applyAiDecision(dec, effectiveBribe ?: 0)
        }
    }

    fun checkAiOnlineStatus() {
        if (apiBaseUrl.isBlank() || apiKey.isBlank() || apiModel.isBlank()) {
            aiOnlineState = "UNCONFIGURED"
            return
        }
        aiOnlineState = "CHECKING"
        scope.launch {
            val (ok, _) = aiClient.testConnection(apiBaseUrl, apiModel, apiKey)
            aiOnlineState = if (ok) "ONLINE" else "OFFLINE"
        }
    }

    fun clearAiChatLogs() {
        aiLogs.clear()
        appendAiLog(
            AiChatLog(
                isUser = false,
                text = "对话记录已清理，上下文记忆已重置（本局监管档案表与长期记忆保留）。",
                sourceTag = "SYSTEM",
                timeText = nowTime(),
            )
        )
        showToast("AI 对话记录已清理")
    }

    fun clearAppCache() {
        var freedBytes = 0L
        fun deleteDirContents(dir: File?) {
            if (dir == null || !dir.exists()) return
            dir.listFiles()?.forEach { child ->
                if (child.isDirectory) {
                    deleteDirContents(child)
                    child.delete()
                } else {
                    freedBytes += child.length()
                    child.delete()
                }
            }
        }
        try {
            deleteDirContents(context.cacheDir)
        } catch (_: Exception) {
        }
        auditLogs.clear()
        fateHistory.clear()
        rouletteHistory.clear()
        try {
            File(context.filesDir, "game_history.json").delete()
        } catch (_: Exception) {
        }
        val freedKb = (freedBytes / 1024L).coerceAtLeast(0L)
        showToast("已清除缓存与历史日志（释放 ${freedKb} KB）")
    }

    private fun applyAiDecision(dec: AiDecision, bribeCoins: Int) {
        val wardenName = activePersona().name
        if (dec.action == "reward_coins") {
            val today = todayDateKey()
            if (lastAiRewardDate != today) {
                lastAiRewardDate = today
                dailyAiRewardCount = 0
                dailyAiRewardCoins = 0
            }
            val now = System.currentTimeMillis()
            if (now < aiRewardCooldownUntilMs) {
                val minsLeft = ((aiRewardCooldownUntilMs - now) / 60_000L).coerceAtLeast(1L)
                appendAiLog(AiChatLog(isUser = false, text = "系统防刷：AI 赏赐冷却中（剩余 $minsLeft 分钟）", sourceTag = "EVENT", timeText = nowTime()))
                return
            }
            if (dailyAiRewardCount >= 3) {
                appendAiLog(AiChatLog(isUser = false, text = "系统防刷：今日 AI 赏赐次数已达上限 (3/3)", sourceTag = "EVENT", timeText = nowTime()))
                return
            }
            val remainingCap = (60 - dailyAiRewardCoins).coerceAtLeast(0)
            if (remainingCap <= 0) {
                appendAiLog(AiChatLog(isUser = false, text = "系统防刷：今日 AI 赏赐金币已达上限 (60/60)", sourceTag = "EVENT", timeText = nowTime()))
                return
            }
            val granted = dec.coins.coerceIn(1, 30).coerceAtMost(remainingCap)
            coins += granted
            dailyAiRewardCount++
            dailyAiRewardCoins += granted
            aiRewardCooldownUntilMs = now + 30 * 60_000L
            persistCoreState()
            appendAiLog(AiChatLog(isUser = false, text = "$wardenName 心情不错，赏赐了 +$granted 金币（今日 ${dailyAiRewardCoins}/60）", sourceTag = "EVENT", timeText = nowTime()))
            addAudit("AI 赏赐 +$granted 金币")
            showToast("$wardenName 赏赐了 +$granted 金币")
            return
        }
        val s = session ?: return
        when (dec.action) {
            "add_time" -> {
                val hp = ((dec.minutes / 60.0) * 200).toInt().coerceAtLeast(1)
                session = s.copy(
                    bossHpCurrent = s.bossHpCurrent + hp,
                    bossHpMax = s.bossHpMax + hp,
                    baseHours = s.baseHours?.plus(dec.minutes / 60.0),
                    totalBossRegenHp = s.totalBossRegenHp + hp,
                )
                aiRecordTable = aiRecordTable.copy(
                    addTimeCount = aiRecordTable.addTimeCount + 1,
                    addTimeTotalMinutes = aiRecordTable.addTimeTotalMinutes + dec.minutes,
                )
                appendAiLog(AiChatLog(isUser = false, text = "$wardenName 为你加时了 ${dec.minutes} 分钟（Boss +$hp HP）", sourceTag = "EVENT", timeText = nowTime()))
                addAudit("AI 监管加时 ${dec.minutes} 分钟 (+$hp HP)")
                showToast("AI 监管已加时 ${dec.minutes} 分钟")
            }
            "reduce_time" -> {
                val hp = ((dec.minutes / 60.0) * 200).toInt()
                session = s.copy(bossHpCurrent = (s.bossHpCurrent - hp).coerceAtLeast(0))
                aiRecordTable = aiRecordTable.copy(
                    reduceTimeCount = aiRecordTable.reduceTimeCount + 1,
                    reduceTimeTotalMinutes = aiRecordTable.reduceTimeTotalMinutes + dec.minutes,
                )
                appendAiLog(AiChatLog(isUser = false, text = "$wardenName 为你减时了 ${dec.minutes} 分钟（Boss -$hp HP）", sourceTag = "EVENT", timeText = nowTime()))
                if (session?.bossHpCurrent == 0) handleBossDefeated()
            }
            "freeze_lock" -> {
                val base = maxOf(s.frozenUntilMs, System.currentTimeMillis())
                session = s.copy(frozenUntilMs = base + dec.minutes * 60_000L)
                aiRecordTable = aiRecordTable.copy(
                    freezeCount = aiRecordTable.freezeCount + 1,
                    freezeTotalMinutes = aiRecordTable.freezeTotalMinutes + dec.minutes,
                )
                appendAiLog(AiChatLog(isUser = false, text = "$wardenName 冻结了时间锁 ${dec.minutes} 分钟", sourceTag = "EVENT", timeText = nowTime()))
                addAudit("AI 监管冻结 ${dec.minutes} 分钟")
                showToast("AI 监管已冻结 ${dec.minutes} 分钟")
            }
            "unfreeze_lock" -> {
                session = s.copy(frozenUntilMs = 0L)
                appendAiLog(AiChatLog(isUser = false, text = "$wardenName 解除了时间锁冻结", sourceTag = "EVENT", timeText = nowTime()))
            }
            "unlock_now" -> {
                appendAiLog(AiChatLog(isUser = false, text = "$wardenName 批准了立即开锁", sourceTag = "EVENT", timeText = nowTime()))
                executeUnlock("AI_WARDEN_UNLOCK")
            }
            "approve_temp_unlock" -> {
                appendAiLog(AiChatLog(isUser = false, text = "$wardenName 批准了临时放风", sourceTag = "EVENT", timeText = nowTime()))
                executeUnlock("TEMP_BREAK")
            }
            "reject_request" -> {
                aiRecordTable = aiRecordTable.copy(rejectCount = aiRecordTable.rejectCount + 1)
                appendAiLog(AiChatLog(isUser = false, text = "$wardenName 驳回了你的申请", sourceTag = "EVENT", timeText = nowTime()))
            }
            "respond_bribe" -> {
                val offer = (if (bribeCoins > 0) bribeCoins else dec.coins).coerceAtLeast(0)
                if (dec.bribeDecision == "ACCEPT") {
                    if (offer <= 0 || coins < offer) {
                        appendAiLog(AiChatLog(isUser = false, text = "金币不足，贿赂未生效", sourceTag = "EVENT", timeText = nowTime()))
                    } else {
                        coins -= offer
                        dailyBribeCount++
                        persistCoreState()
                        appendAiLog(AiChatLog(isUser = false, text = "$wardenName 接受了贿赂（-$offer 金币）", sourceTag = "EVENT", timeText = nowTime()))
                        when (dec.bribeExecution) {
                            "TEMP_UNLOCK_15M" -> executeUnlock("TEMP_BREAK")
                            "DEFROST" -> clearFreeze()
                        }
                    }
                } else if (dec.bribeDecision == "REJECT") {
                    val lost = if (offer > 0) ((offer + 1) / 2).coerceAtMost(coins) else 0
                    coins = (coins - lost).coerceAtLeast(0)
                    dailyBribeCount++
                    persistCoreState()
                    appendAiLog(AiChatLog(isUser = false, text = "$wardenName 拒绝了贿赂并没收了 $lost 金币", sourceTag = "EVENT", timeText = nowTime()))
                } else if (dec.bribeDecision == "COUNTER_OFFER") {
                    appendAiLog(AiChatLog(isUser = false, text = "$wardenName 要求提高贿赂至 ${dec.bribeCounterCoins} 金币", sourceTag = "EVENT", timeText = nowTime()))
                }
            }
        }
    }

    fun applyBossRegen(amount: Int, reason: String) {
        val s = session ?: return
        if (shieldNextPenalty) {
            shieldNextPenalty = false
            addAudit("免死金牌生效：已抵消本次回血 ($reason)")
            showToast("免死金牌生效：已抵消本次回血！")
            persistCoreState()
            return
        }
        val cap = (s.bossHpMax * 0.25).toInt()
        val allowed = amount.coerceAtMost((cap - s.totalBossRegenHp).coerceAtLeast(0))
        session = s.copy(
            bossHpCurrent = (s.bossHpCurrent + allowed).coerceAtMost(s.bossHpMax),
            totalBossRegenHp = s.totalBossRegenHp + allowed,
        )
        addAudit("$reason：Boss 回血 +$allowed HP")
        persistCoreState()
    }

    fun updateKeepAlive(enabled: Boolean) {
        keepAliveEnabled = enabled
        try {
            if (enabled) LockboxKeepAliveService.start(context)
            else LockboxKeepAliveService.stop(context)
        } catch (_: Exception) {
        }
        persistCoreState()
        showToast(if (enabled) "后台保活服务已开启" else "后台保活服务已关闭")
    }

    fun useInventoryItem(itemName: String) {
        val count = inventory[itemName] ?: 0
        if (count <= 0) {
            showToast("背包中没有该道具")
            return
        }
        val remaining = count - 1
        if (remaining <= 0) inventory.remove(itemName) else inventory[itemName] = remaining
        when (itemName) {
            "5 秒透视卡" -> activateXray5s()
            "强制解冻剂" -> clearFreeze()
            "临时放风券" -> executeUnlock("TEMP_BREAK")
            "时间削减券" -> {
                dealDamage(200, "ITEM", "使用时间削减券")
                showToast("已使用时间削减券：造成 200 HP 伤害")
            }
            "免死金牌" -> {
                shieldNextPenalty = true
                addAudit("激活免死金牌：将自动抵消下一次 Boss 回血")
                showToast("免死金牌已激活，将抵消下次回血！")
            }
            "特批请假条" -> {
                san = (san + 15).coerceAtMost(100)
                addAudit("使用特批请假条：豁免违规并恢复 +15 SAN")
                showToast("特批请假条生效：SAN +15")
            }
            "免打扰耳塞" -> {
                addAudit("使用免打扰耳塞：未来 6 小时屏蔽突击点名")
                showToast("免打扰耳塞已生效（6小时）")
            }
            else -> showToast("已使用 $itemName")
        }
        persistCoreState()
    }

    fun persistCoreState() {
        try {
            val root = JSONObject().apply {
                put("lockState", lockState.name)
                put("coins", coins)
                put("freeShards", freeShards)
                put("honorPoints", honorPoints)
                put("san", san)
                put("equippedTitle", equippedTitle)
                put("equippedFrame", equippedFrame)
                put("loanActive", loanActive)
                put("shieldNextPenalty", shieldNextPenalty)
                put("keepAliveEnabled", keepAliveEnabled)
                put("focusMinutesSetting", focusMinutesSetting)
                put("strictAntiSwitch", strictAntiSwitch)
                put("dailyAiRewardCount", dailyAiRewardCount)
                put("dailyAiRewardCoins", dailyAiRewardCoins)
                put("lastAiRewardDate", lastAiRewardDate)
                put("aiRewardCooldownUntilMs", aiRewardCooldownUntilMs)
                put("activePersonaId", activePersonaId)
                val personaArr = JSONArray()
                personas.forEach { per ->
                    personaArr.put(JSONObject().apply {
                        put("personaId", per.personaId)
                        put("name", per.name)
                        put("userNickname", per.userNickname)
                        put("personalityTraits", per.personalityTraits)
                        put("backstory", per.backstory)
                        put("strictness", per.strictness)
                        put("greediness", per.greediness)
                        put("provocationRate", per.provocationRate)
                        put("customSystemPrompt", per.customSystemPrompt)
                        put("isPreset", per.isPreset)
                    })
                }
                put("personas", personaArr)
                val qteArr = JSONArray()
                qteBank.forEach { q ->
                    qteArr.put(JSONObject().apply {
                        put("id", q.id)
                        put("question", q.question)
                        put("answer", q.answer)
                    })
                }
                put("qteBank", qteArr)
                val schObj = JSONObject()
                schedules.forEach { (dateKey, list) ->
                    val arr = JSONArray()
                    list.forEach { item ->
                        arr.put(JSONObject().apply {
                            put("id", item.id)
                            put("title", item.title)
                            put("targetMinutes", item.targetMinutes)
                            put("done", item.done)
                        })
                    }
                    schObj.put(dateKey, arr)
                }
                put("schedules", schObj)
                put("ownedHonorIds", JSONArray(ownedHonorIds))
                val invObj = JSONObject()
                inventory.forEach { (k, v) -> invObj.put(k, v) }
                put("inventory", invObj)
                put("clockAnchor", JSONObject().apply {
                    put("bootCount", clockAnchor.bootCount)
                    put("lastElapsedRealtimeMs", clockAnchor.lastElapsedRealtimeMs)
                    put("lastWallClockMs", clockAnchor.lastWallClockMs)
                    put("accumulatedLockedMs", clockAnchor.accumulatedLockedMs)
                })
                put("aiRecordTable", JSONObject().apply {
                    put("unlockRequestCount", aiRecordTable.unlockRequestCount)
                    put("addTimeCount", aiRecordTable.addTimeCount)
                    put("addTimeTotalMinutes", aiRecordTable.addTimeTotalMinutes)
                    put("reduceTimeCount", aiRecordTable.reduceTimeCount)
                    put("reduceTimeTotalMinutes", aiRecordTable.reduceTimeTotalMinutes)
                    put("freezeCount", aiRecordTable.freezeCount)
                    put("freezeTotalMinutes", aiRecordTable.freezeTotalMinutes)
                    put("rejectCount", aiRecordTable.rejectCount)
                })
                val diaArr = JSONArray()
                diaryEntries.forEach { d ->
                    diaArr.put(JSONObject().apply {
                        put("id", d.id)
                        put("dateText", d.dateText)
                        put("text", d.text)
                        put("sealed", d.sealed)
                    })
                }
                put("diaryEntries", diaArr)
                session?.let { s ->
                    put("session", JSONObject().apply {
                        put("sessionId", s.sessionId)
                        put("mode", s.mode.name)
                        if (s.floor != null) put("floor", s.floor)
                        put("wasRandomBoss", s.wasRandomBoss)
                        put("bossId", s.bossId)
                        put("bossName", s.bossName)
                        put("bossWeakness", s.bossWeakness)
                        put("bossWeaknessType", s.bossWeaknessType)
                        put("bossWeaknessBonus", s.bossWeaknessBonus)
                        put("bossHpMax", s.bossHpMax)
                        put("bossHpCurrent", s.bossHpCurrent)
                        put("totalBossRegenHp", s.totalBossRegenHp)
                        put("shieldHp", s.shieldHp)
                        put("frozenUntilMs", s.frozenUntilMs)
                        if (s.baseHours != null) put("baseHours", s.baseHours)
                        if (s.maxLockMs != null) put("maxLockMs", s.maxLockMs)
                        put("allowAiUnlock", s.allowAiUnlock)
                        put("wardenMode", s.wardenMode.name)
                        if (s.remoteRoomId != null) put("remoteRoomId", s.remoteRoomId)
                        if (s.remoteControlToken != null) put("remoteControlToken", s.remoteControlToken)
                        put("recoveryHint", s.recoveryHint)
                        put("fogEnabled", s.fogEnabled)
                        put("lastIdleCoinBlock", s.lastIdleCoinBlock)
                    })
                }
            }
            File(context.filesDir, "core_state_v1.json").writeText(root.toString())
        } catch (_: Exception) {
        }
    }

    private fun restoreCoreState() {
        val coreFile = File(context.filesDir, "core_state_v1.json")
        val raw = if (coreFile.exists()) {
            try { coreFile.readText() } catch (_: Exception) { null }
        } else {
            encryptedPrefs.getString("core_state_v1", null)?.also { legacy ->
                try {
                    coreFile.writeText(legacy)
                    encryptedPrefs.edit().remove("core_state_v1").apply()
                } catch (_: Exception) {
                }
            }
        } ?: return
        try {
            val root = JSONObject(raw)
            lockState = try {
                LockLifecycleState.valueOf(root.optString("lockState", LockLifecycleState.IDLE.name))
            } catch (_: Exception) {
                LockLifecycleState.IDLE
            }
            coins = root.optInt("coins", coins)
            freeShards = root.optInt("freeShards", freeShards)
            honorPoints = root.optInt("honorPoints", honorPoints)
            san = root.optInt("san", san)
            equippedTitle = root.optString("equippedTitle", equippedTitle)
            equippedFrame = root.optString("equippedFrame", equippedFrame)
            loanActive = root.optBoolean("loanActive", false)
            shieldNextPenalty = root.optBoolean("shieldNextPenalty", false)
            keepAliveEnabled = root.optBoolean("keepAliveEnabled", false)
            focusMinutesSetting = root.optInt("focusMinutesSetting", 25)
            strictAntiSwitch = root.optBoolean("strictAntiSwitch", true)
            dailyAiRewardCount = root.optInt("dailyAiRewardCount", 0)
            dailyAiRewardCoins = root.optInt("dailyAiRewardCoins", 0)
            lastAiRewardDate = root.optString("lastAiRewardDate", "")
            aiRewardCooldownUntilMs = root.optLong("aiRewardCooldownUntilMs", 0L)
            activePersonaId = root.optString("activePersonaId", activePersonaId)
            root.optJSONArray("personas")?.let { arr ->
                if (arr.length() > 0) {
                    personas.clear()
                    for (i in 0 until arr.length()) {
                        val po = arr.getJSONObject(i)
                        personas.add(
                            AiPersona(
                                personaId = po.getString("personaId"),
                                name = po.getString("name"),
                                userNickname = po.getString("userNickname"),
                                personalityTraits = po.getString("personalityTraits"),
                                backstory = po.getString("backstory"),
                                strictness = po.optInt("strictness", 50),
                                greediness = po.optInt("greediness", 50),
                                provocationRate = po.optInt("provocationRate", 50),
                                customSystemPrompt = po.optString("customSystemPrompt", ""),
                                isPreset = po.optBoolean("isPreset", true),
                            )
                        )
                    }
                }
            }
            root.optJSONArray("qteBank")?.let { arr ->
                if (arr.length() > 0) {
                    qteBank.clear()
                    for (i in 0 until arr.length()) {
                        val qo = arr.getJSONObject(i)
                        qteBank.add(QteItem(qo.getString("id"), qo.getString("question"), qo.getString("answer")))
                    }
                }
            }
            root.optJSONObject("schedules")?.let { schObj ->
                val keys = schObj.keys()
                while (keys.hasNext()) {
                    val dateKey = keys.next()
                    val arr = schObj.optJSONArray(dateKey) ?: continue
                    val list = mutableListOf<ScheduleItem>()
                    for (i in 0 until arr.length()) {
                        val itemObj = arr.getJSONObject(i)
                        list.add(
                            ScheduleItem(
                                id = itemObj.getString("id"),
                                title = itemObj.getString("title"),
                                targetMinutes = itemObj.optInt("targetMinutes", 25),
                                done = itemObj.optBoolean("done", false),
                            )
                        )
                    }
                    schedules[dateKey] = list
                }
            }

            root.optJSONArray("ownedHonorIds")?.let { arr ->
                ownedHonorIds.clear()
                for (i in 0 until arr.length()) ownedHonorIds.add(arr.getString(i))
            }
            root.optJSONObject("inventory")?.let { invObj ->
                inventory.clear()
                val keys = invObj.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    val v = invObj.optInt(k, 0)
                    if (v > 0) inventory[k] = v
                }
            }
            root.optJSONObject("clockAnchor")?.let { ca ->
                clockAnchor = ClockAnchor(
                    bootCount = ca.optInt("bootCount", 1),
                    lastElapsedRealtimeMs = ca.optLong("lastElapsedRealtimeMs", System.currentTimeMillis()),
                    lastWallClockMs = ca.optLong("lastWallClockMs", System.currentTimeMillis()),
                    accumulatedLockedMs = ca.optLong("accumulatedLockedMs", 0L),
                )
            }
            root.optJSONObject("aiRecordTable")?.let { rt ->
                aiRecordTable = AiWardenRecordTable(
                    unlockRequestCount = rt.optInt("unlockRequestCount", 0),
                    addTimeCount = rt.optInt("addTimeCount", 0),
                    addTimeTotalMinutes = rt.optInt("addTimeTotalMinutes", 0),
                    reduceTimeCount = rt.optInt("reduceTimeCount", 0),
                    reduceTimeTotalMinutes = rt.optInt("reduceTimeTotalMinutes", 0),
                    freezeCount = rt.optInt("freezeCount", 0),
                    freezeTotalMinutes = rt.optInt("freezeTotalMinutes", 0),
                    rejectCount = rt.optInt("rejectCount", 0),
                )
            }
            root.optJSONArray("diaryEntries")?.let { arr ->
                diaryEntries.clear()
                for (i in 0 until arr.length()) {
                    val d = arr.getJSONObject(i)
                    diaryEntries.add(
                        DiaryEntry(
                            id = d.getString("id"),
                            dateText = d.getString("dateText"),
                            text = d.getString("text"),
                            sealed = d.optBoolean("sealed", true),
                        )
                    )
                }
            }
            root.optJSONObject("session")?.let { so ->
                session = LockSession(
                    sessionId = so.getString("sessionId"),
                    mode = LockMode.valueOf(so.optString("mode", LockMode.SOLO.name)),
                    floor = if (so.has("floor")) so.getInt("floor") else null,
                    wasRandomBoss = so.optBoolean("wasRandomBoss", false),
                    bossId = so.getString("bossId"),
                    bossName = so.getString("bossName"),
                    bossWeakness = so.optString("bossWeakness", ""),
                    bossWeaknessType = so.optString("bossWeaknessType", "FOCUS"),
                    bossWeaknessBonus = so.optDouble("bossWeaknessBonus", 0.3),
                    bossHpMax = so.getInt("bossHpMax"),
                    bossHpCurrent = so.getInt("bossHpCurrent"),
                    totalBossRegenHp = so.optInt("totalBossRegenHp", 0),
                    shieldHp = so.optInt("shieldHp", 0),
                    frozenUntilMs = so.optLong("frozenUntilMs", 0L),
                    baseHours = if (so.has("baseHours")) so.getDouble("baseHours") else null,
                    maxLockMs = if (so.has("maxLockMs")) so.getLong("maxLockMs") else null,
                    allowAiUnlock = so.optBoolean("allowAiUnlock", false),
                    wardenMode = WardenMode.valueOf(so.optString("wardenMode", WardenMode.SYSTEM.name)),
                    remoteRoomId = if (so.has("remoteRoomId")) so.getString("remoteRoomId") else null,
                    remoteControlToken = if (so.has("remoteControlToken")) so.getString("remoteControlToken") else null,
                    recoveryHint = so.optString("recoveryHint", "****"),
                    fogEnabled = so.optBoolean("fogEnabled", false),
                    lastIdleCoinBlock = so.optLong("lastIdleCoinBlock", 0L),
                )
            }
        } catch (_: Exception) {
        }
    }

    fun addDiaryEntry(text: String) {
        if (text.isBlank()) return
        val isLocked = lockState == LockLifecycleState.LOCKED || lockState == LockLifecycleState.TEMP_UNLOCKED
        diaryEntries.add(
            0,
            DiaryEntry(
                id = "dia_${System.currentTimeMillis()}",
                dateText = "${todayDateKey()} ${nowTime()}",
                text = text.trim(),
                sealed = isLocked,
            )
        )
        san = (san + 5).coerceAtMost(100)
        awardCoins(15, "加密日记奖励")
        showToast(if (isLocked) "日记已加密封存，开盒后解封 (+15币 / +5 SAN)" else "日记已记录 (+15币)")
    }

    fun addSchedule(dateKey: String, title: String, mins: Int) {
        val cur = schedules[dateKey].orEmpty()
        schedules[dateKey] = cur + ScheduleItem("sch_${System.currentTimeMillis()}", title.trim(), mins.coerceAtLeast(5), false)
        persistCoreState()
    }

    fun completeSchedule(dateKey: String, id: String) {
        val cur = schedules[dateKey] ?: return
        val target = cur.find { it.id == id } ?: return
        if (!target.done) {
            schedules[dateKey] = cur.map { if (it.id == id) it.copy(done = true) else it }
            dealDamage(200, "DAILY", "完成日程: ${target.title}")
            persistCoreState()
        }
    }

    private fun appendAiLog(log: AiChatLog) {
        aiLogs.add(log)
        while (aiLogs.size > 30) {
            aiLogs.removeAt(0)
        }
        persistAiChatLogs()
    }

    fun addLongTermMemory(text: String) {
        val clean = text.trim()
        if (clean.isEmpty()) return
        aiLongTermMemories.add(clean)
        persistLongTermMemories()
        showToast("已添加永久长期记忆")
    }

    fun removeLongTermMemory(index: Int) {
        if (index !in aiLongTermMemories.indices) return
        aiLongTermMemories.removeAt(index)
        persistLongTermMemories()
        showToast("已删除该条长期记忆")
    }

    private fun persistAiChatLogs() {
        try {
            val arr = JSONArray()
            aiLogs.forEach { log ->
                arr.put(JSONObject().apply {
                    put("isUser", log.isUser)
                    put("text", log.text)
                    put("sourceTag", log.sourceTag)
                    put("timeText", log.timeText)
                    put("timestampMs", log.timestampMs)
                })
            }
            File(context.filesDir, "ai_chat_logs.json").writeText(arr.toString())
        } catch (_: Exception) {
        }
    }

    private fun restoreAiChatLogs() {
        val file = File(context.filesDir, "ai_chat_logs.json")
        if (!file.exists()) return
        try {
            val arr = JSONArray(file.readText())
            val cutoffMs = System.currentTimeMillis() - 7L * 24 * 3600_000L
            val restored = mutableListOf<AiChatLog>()
            var pruned = false
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                val ts = obj.optLong("timestampMs", System.currentTimeMillis())
                if (ts < cutoffMs) {
                    pruned = true
                    continue
                }
                restored.add(
                    AiChatLog(
                        isUser = obj.getBoolean("isUser"),
                        text = obj.getString("text"),
                        sourceTag = obj.getString("sourceTag"),
                        timeText = obj.getString("timeText"),
                        timestampMs = ts,
                    )
                )
            }
            if (restored.isNotEmpty()) {
                aiLogs.clear()
                aiLogs.addAll(restored.takeLast(30))
                if (pruned) persistAiChatLogs()
            } else if (pruned) {
                persistAiChatLogs()
            }
        } catch (_: Exception) {
        }
    }

    private fun persistLongTermMemories() {
        try {
            val arr = JSONArray(aiLongTermMemories)
            File(context.filesDir, "ai_long_term_memory.json").writeText(arr.toString())
        } catch (_: Exception) {
        }
    }

    private fun restoreLongTermMemories() {
        val file = File(context.filesDir, "ai_long_term_memory.json")
        if (!file.exists()) return
        try {
            val arr = JSONArray(file.readText())
            aiLongTermMemories.clear()
            for (i in 0 until arr.length()) {
                val item = arr.optString(i, "").trim()
                if (item.isNotEmpty()) aiLongTermMemories.add(item)
            }
        } catch (_: Exception) {
        }
    }

    fun addAudit(msg: String) {
        auditLogs.add(0, "[${nowTime()}] $msg")
        if (auditLogs.size > 30) auditLogs.removeAt(auditLogs.lastIndex)
    }

    private fun persistGameHistory() {
        try {
            val obj = JSONObject().apply {
                put("fateHistory", JSONArray(fateHistory))
                put("rouletteHistory", JSONArray(rouletteHistory))
                put("auditLogs", JSONArray(auditLogs.take(30)))
            }
            File(context.filesDir, "game_history.json").writeText(obj.toString())
        } catch (_: Exception) {
        }
    }

    private fun restoreGameHistory() {
        val file = File(context.filesDir, "game_history.json")
        if (!file.exists()) return
        try {
            val obj = JSONObject(file.readText())
            obj.optJSONArray("fateHistory")?.let { arr ->
                fateHistory.clear()
                for (i in 0 until arr.length().coerceAtMost(10)) fateHistory.add(arr.getString(i))
            }
            obj.optJSONArray("rouletteHistory")?.let { arr ->
                rouletteHistory.clear()
                for (i in 0 until arr.length().coerceAtMost(10)) rouletteHistory.add(arr.getString(i))
            }
            obj.optJSONArray("auditLogs")?.let { arr ->
                auditLogs.clear()
                for (i in 0 until arr.length().coerceAtMost(30)) auditLogs.add(arr.getString(i))
            }
        } catch (_: Exception) {
        }
    }

    fun showToast(msg: String) {
        toastMessage = msg
    }

    fun todayDateKey(): String = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())
    private fun nowTime(): String = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())
}
