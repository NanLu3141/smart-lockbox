package com.lockbox.app.data

import android.content.Context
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
import com.lockbox.app.core.AiChatLog
import com.lockbox.app.core.AiPersona
import com.lockbox.app.core.ClockAnchor
import com.lockbox.app.core.GameCatalog
import com.lockbox.app.core.LockLifecycleState
import com.lockbox.app.core.LockMode
import com.lockbox.app.core.LockSession
import com.lockbox.app.core.MonotonicClockEngine
import com.lockbox.app.core.QteItem
import com.lockbox.app.core.ScheduleItem
import com.lockbox.app.core.UnlockCodeUtil
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class AppStateStore(
    private val context: Context,
    val ble: RealBleLockController,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val aiClient = AiWardenClient()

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
    var equippedTitle by mutableStateOf("")
    var equippedFrame by mutableStateOf("")

    var coins by mutableIntStateOf(280)
    var freeShards by mutableIntStateOf(120)
    var honorPoints by mutableIntStateOf(50)
    var comboMultiplier by mutableStateOf(1.0)
    var dailyFocusCount by mutableIntStateOf(0)
    var dailyTaskCount by mutableIntStateOf(0)
    var dailyBribeCount by mutableIntStateOf(0)
    var loanActive by mutableStateOf(false)
    var adrenalineUntilMs by mutableStateOf(0L)
    var adrenalineExtraEarned by mutableIntStateOf(0)

    var focusMinutesSetting by mutableIntStateOf(25)
    var strictAntiSwitch by mutableStateOf(true)
    val qteBank = mutableStateListOf<QteItem>().apply { addAll(GameCatalog.defaultQteBank) }
    val ownedHonorIds = mutableStateListOf<String>()
    val inventory = mutableStateMapOf<String, Int>()
    val schedules = mutableStateMapOf<String, MutableList<ScheduleItem>>()
    val auditLogs = mutableStateListOf<String>()

    var apiBaseUrl by mutableStateOf("")
    var apiModel by mutableStateOf("deepseek-chat")
    var apiKey by mutableStateOf("")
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

    var toastMessage by mutableStateOf<String?>(null)

    init {
        apiBaseUrl = encryptedPrefs.getString("api_base_url", "") ?: ""
        apiModel = encryptedPrefs.getString("api_model", "deepseek-chat") ?: "deepseek-chat"
        apiKey = encryptedPrefs.getString("api_key", "") ?: ""
        val today = todayDateKey()
        schedules[today] = mutableListOf(
            ScheduleItem("sch_1", "完成 1 次防切出专注", 25, false)
        )
        startClockTicker()
    }

    private fun startClockTicker() {
        scope.launch {
            while (true) {
                delay(1000)
                val s = session ?: continue
                if (lockState == LockLifecycleState.LOCKED) {
                    val (updated, deltaMs) = MonotonicClockEngine.advance(context, clockAnchor)
                    clockAnchor = updated
                    val isFrozen = s.frozenUntilMs > System.currentTimeMillis()
                    if (!isFrozen && deltaMs >= 60_000) {
                        val mins = (deltaMs / 60_000).toInt()
                        val newHp = (s.bossHpCurrent - mins).coerceAtLeast(0)
                        session = s.copy(bossHpCurrent = newHp)
                    }
                    if (s.maxLockMs != null && clockAnchor.accumulatedLockedMs >= s.maxLockMs) {
                        lockState = LockLifecycleState.UNLOCKABLE
                        addAudit("触达最大锁时间，已开放开锁")
                    } else if (session?.bossHpCurrent == 0) {
                        handleBossDefeated()
                    }
                }
            }
        }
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

    fun updatePersona(updated: AiPersona) {
        val idx = personas.indexOfFirst { it.personaId == updated.personaId }
        if (idx >= 0) personas[idx] = updated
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
        showToast("已克隆人设")
    }

    fun startLock(
        mode: LockMode,
        totalMinutes: Long,
        maxLockHours: Long,
        bossIdOrRandom: String,
        allowAiUnlock: Boolean,
        unlockCode16: String,
    ) {
        scope.launch {
            lockState = LockLifecycleState.VERIFYING_LOCK
            val bleRes = ble.sendLock()
            if (bleRes.isFailure) {
                lockState = LockLifecycleState.IDLE
                showToast("BLE 闭锁失败：${bleRes.exceptionOrNull()?.message ?: "请先连接 KS-CB 设备"}")
                return@launch
            }
            val wasRandom = bossIdOrRandom == "RANDOM"
            val boss = if (wasRandom) GameCatalog.bosses.random()
            else GameCatalog.bosses.find { it.id == bossIdOrRandom } ?: GameCatalog.bosses.first()

            val isEndless = mode == LockMode.ENDLESS
            val hpMax = if (isEndless) boss.refHp.coerceAtMost(144_000)
            else ((totalMinutes.coerceAtLeast(5) / 60.0) * 200).toInt().coerceAtLeast(20)

            val maxLockMs = if (!isEndless && maxLockHours > 0) maxLockHours * 3600_000L else null
            clockAnchor = ClockAnchor(bootCount = MonotonicClockEngine.currentBootCount(context))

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
                allowAiUnlock = allowAiUnlock,
                recoveryHint = UnlockCodeUtil.format(unlockCode16).take(4) + "-****",
            )
            lockState = LockLifecycleState.LOCKED
            addAudit("BLE 写入 01 00 闭锁成功！Boss=${boss.name}")
            showToast("已发送 01 00 指令正式上锁")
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
                addAudit("已发送 01 06 临时放风开锁")
                showToast("已发送 01 06 临时开锁")
            } else {
                val honorBonus = coins / 10
                honorPoints += honorBonus
                coins = 0
                lockState = LockLifecycleState.SETTLED
                session = null
                loanActive = false
                addAudit("已发送 01 06 开锁清算，+$honorBonus 荣誉点")
                showToast("开锁成功！+$honorBonus 荣誉点")
            }
        }
    }

    fun relockFromTemp() {
        scope.launch {
            val res = ble.sendLock()
            if (res.isSuccess) {
                lockState = LockLifecycleState.LOCKED
                addAudit("归队闭锁 01 00 成功")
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
        val dmg = (baseDmg * comboMultiplier * (1.0 + bonus)).toInt()
        val newHp = (s.bossHpCurrent - dmg).coerceAtLeast(0)
        session = s.copy(bossHpCurrent = newHp)
        addAudit("[$label] 造成 $dmg HP 伤害")
        if (newHp == 0) handleBossDefeated()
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
    }

    fun sendToAi(message: String, bribeCoins: Int? = null, bribeGoal: String? = null, bribePlea: String? = null) {
        val userText = if (bribeCoins != null) "[上交 $bribeCoins 金币] 诉求：$bribeGoal | $bribePlea" else message
        aiLogs.add(AiChatLog(isUser = true, text = userText, sourceTag = "已发送", timeText = nowTime()))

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
                bribeCoins = bribeCoins,
                bribeGoal = bribeGoal,
                bribePlea = bribePlea,
            )
            aiLogs.add(AiChatLog(isUser = false, text = dec.reply, sourceTag = "${dec.sourceTag} · ${dec.action}", timeText = nowTime()))
            applyAiDecision(dec, bribeCoins ?: 0)
        }
    }

    private fun applyAiDecision(dec: AiDecision, bribeCoins: Int) {
        val s = session ?: return
        when (dec.action) {
            "add_time" -> {
                val hp = ((dec.minutes / 60.0) * 200).toInt()
                val cap = (s.bossHpMax * 0.25).toInt()
                val add = hp.coerceAtMost((cap - s.totalBossRegenHp).coerceAtLeast(0))
                session = s.copy(bossHpCurrent = (s.bossHpCurrent + add).coerceAtMost(s.bossHpMax), totalBossRegenHp = s.totalBossRegenHp + add)
            }
            "reduce_time" -> {
                val hp = ((dec.minutes / 60.0) * 200).toInt()
                session = s.copy(bossHpCurrent = (s.bossHpCurrent - hp).coerceAtLeast(0))
                if (session?.bossHpCurrent == 0) handleBossDefeated()
            }
            "freeze_lock" -> session = s.copy(frozenUntilMs = System.currentTimeMillis() + dec.minutes * 60_000L)
            "unfreeze_lock" -> session = s.copy(frozenUntilMs = 0L)
            "unlock_now" -> executeUnlock("AI_WARDEN_UNLOCK")
            "approve_temp_unlock" -> executeUnlock("TEMP_BREAK")
            "respond_bribe" -> {
                if (dec.bribeDecision == "ACCEPT") {
                    coins = (coins - bribeCoins).coerceAtLeast(0)
                    dailyBribeCount++
                    if (dec.bribeExecution == "TEMP_UNLOCK_15M") executeUnlock("TEMP_BREAK")
                } else if (dec.bribeDecision == "REJECT") {
                    val lost = bribeCoins - (bribeCoins / 2)
                    coins = (coins - lost).coerceAtLeast(0)
                    dailyBribeCount++
                }
            }
        }
    }

    fun addSchedule(dateKey: String, title: String, mins: Int) {
        val list = schedules.getOrPut(dateKey) { mutableListOf() }
        list.add(ScheduleItem("sch_${System.currentTimeMillis()}", title.trim(), mins.coerceAtLeast(5), false))
    }

    fun completeSchedule(dateKey: String, id: String) {
        val list = schedules[dateKey] ?: return
        val idx = list.indexOfFirst { it.id == id }
        if (idx >= 0 && !list[idx].done) {
            list[idx] = list[idx].copy(done = true)
            dealDamage(200, "DAILY", "完成日程: ${list[idx].title}")
        }
    }

    fun addAudit(msg: String) {
        auditLogs.add(0, "[${nowTime()}] $msg")
        if (auditLogs.size > 50) auditLogs.removeAt(auditLogs.lastIndex)
    }

    fun showToast(msg: String) {
        toastMessage = msg
    }

    fun todayDateKey(): String = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())
    private fun nowTime(): String = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())
}
