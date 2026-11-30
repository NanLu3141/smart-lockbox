package com.lockbox.app.ai

import com.lockbox.app.core.AiPersona
import com.lockbox.app.core.LockSession
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

data class AiDecision(
    val sourceTag: String,
    val reply: String,
    val action: String,
    val minutes: Int = 0,
    val coins: Int = 0,
    val bribeDecision: String = "",
    val bribeCounterCoins: Int = 0,
    val bribeExecution: String = "",
    val intercepted: Boolean = false,
    val interceptReason: String? = null,
)

object LocalPolicyGuard {
    private val allowed = setOf(
        "none", "add_time", "reduce_time", "freeze_lock", "unfreeze_lock",
        "unlock_now", "approve_temp_unlock", "reject_request", "respond_bribe"
    )

    fun validateAndClamp(raw: AiDecision, session: LockSession?): AiDecision {
        var action = if (raw.action in allowed) raw.action else "none"
        var minutes = raw.minutes
        var intercepted = false
        var reason: String? = null

        if (session == null) {
            if (action != "none") {
                intercepted = true
                reason = "未在锁局中，拦截控制动作"
                action = "none"
            }
            return raw.copy(action = action, intercepted = intercepted, interceptReason = reason)
        }

        if (action == "unlock_now" && !session.allowAiUnlock) {
            return raw.copy(
                action = "reject_request",
                intercepted = true,
                interceptReason = "建房未授权 AI 开锁，已被 LocalPolicyGuard 拦截",
            )
        }

        if (action == "add_time") {
            minutes = if (session.maxLockMs == null) {
                minutes.coerceIn(1, 1440)
            } else {
                val capped = minutes.coerceIn(1, 360)
                val hpNeed = ((capped / 60.0) * 200).toInt()
                val maxRegen = (session.bossHpMax * 0.25).toInt() - session.totalBossRegenHp
                if (hpNeed > maxRegen) {
                    intercepted = true
                    reason = "AI 加时超出 25% 单局上限，已钳位"
                    ((maxRegen / 200.0) * 60).toInt().coerceAtLeast(0)
                } else capped
            }
        } else if (action == "reduce_time") {
            if (minutes !in 1..120) {
                intercepted = true
                reason = "AI 单次减时超出 [1,120] 阈值，已钳位"
                minutes = minutes.coerceIn(1, 120)
            }
        } else if (action == "freeze_lock") {
            if (minutes !in 10..240) {
                intercepted = true
                reason = "AI 冻结超出 [10,240] 阈值，已钳位"
                minutes = minutes.coerceIn(10, 240)
            }
        } else if (action == "approve_temp_unlock") {
            minutes = minutes.coerceIn(5, 30)
        }

        return raw.copy(action = action, minutes = minutes, intercepted = intercepted, interceptReason = reason)
    }
}

class AiWardenClient {
    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build()

    suspend fun requestDecision(
        baseUrl: String,
        model: String,
        apiKey: String,
        persona: AiPersona,
        userName: String,
        lockStateName: String,
        session: LockSession?,
        coins: Int,
        dailyBribeCount: Int,
        userMessage: String,
        bribeCoins: Int? = null,
        bribeGoal: String? = null,
        bribePlea: String? = null,
    ): AiDecision = withContext(Dispatchers.IO) {
        if (baseUrl.isBlank() || apiKey.isBlank() || model.isBlank()) {
            return@withContext AiDecision(
                sourceTag = "OFFLINE_BLOCKED",
                reply = "当前处于离线状态（未配置可用的 AI API 与 Key），所有加时、减时、冻结、开锁及贿赂申请均无效。请先在「我的 → AI 设置」填写 API 与模型。",
                action = "none",
            )
        }

        val layer1 = """你是智能蓝牙锁盒App中的「AI典狱长」。严格只输出纯 JSON 对象（不要 markdown 代码块）：
{"reply":"中文回复","action":"none|add_time|reduce_time|freeze_lock|unfreeze_lock|unlock_now|approve_temp_unlock|reject_request|respond_bribe","params":{"minutes":30,"bribeDecision":"ACCEPT|COUNTER_OFFER|REJECT","bribeCounterCoins":0,"bribeExecution":"CLEAR_LAST_HEAL|DEFROST|TEMP_UNLOCK_15M|SKIP_QTE"}}"""

        val layer2 = """【人设】名称=${persona.name}, 称呼=${persona.userNickname}, 性格=${persona.personalityTraits}, 背景=${persona.backstory}, 严苛=${persona.strictness}, 贪婪=${persona.greediness}, 提示词=${persona.customSystemPrompt}"""
        val layer3 = """【实时上下文】用户=$userName, 状态=$lockStateName, Boss=${session?.bossName ?: "无"}(${session?.bossHpCurrent ?: 0}/${session?.bossHpMax ?: 0}), 允许AI开锁=${session?.allowAiUnlock ?: false}, 金币=$coins, 今日贿赂=$dailyBribeCount/2. ${
            if (bribeCoins != null) "【贿赂请求】上交 $bribeCoins 金币, 诉求=$bribeGoal, 附言=$bribePlea"
            else "【用户消息】$userMessage"
        }"""

        val cleanBase = baseUrl.trim().trimEnd('/')
        val url = if (cleanBase.endsWith("/chat/completions")) cleanBase else "$cleanBase/chat/completions"

        val bodyJson = JSONObject().apply {
            put("model", model.trim())
            put("messages", JSONArray().apply {
                put(JSONObject().put("role", "system").put("content", "$layer1\n$layer2"))
                put(JSONObject().put("role", "user").put("content", layer3))
            })
        }

        return@withContext try {
            val req = Request.Builder()
                .url(url)
                .addHeader("Authorization", "Bearer ${apiKey.trim()}")
                .post(bodyJson.toString().toRequestBody("application/json".toMediaType()))
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) error("HTTP ${resp.code}")
                val rawBody = resp.body?.string().orEmpty()
                val content = JSONObject(rawBody)
                    .getJSONArray("choices")
                    .getJSONObject(0)
                    .getJSONObject("message")
                    .getString("content")
                    .replace(Regex("^```json\\s*", RegexOption.IGNORE_CASE), "")
                    .replace(Regex("```$"), "")
                    .trim()
                val obj = JSONObject(content)
                val params = obj.optJSONObject("params") ?: JSONObject()
                val rawDecision = AiDecision(
                    sourceTag = "LIVE_API",
                    reply = obj.optString("reply", "……"),
                    action = obj.optString("action", "none"),
                    minutes = params.optInt("minutes", 30),
                    bribeDecision = params.optString("bribeDecision", ""),
                    bribeCounterCoins = params.optInt("bribeCounterCoins", 0),
                    bribeExecution = params.optString("bribeExecution", ""),
                )
                LocalPolicyGuard.validateAndClamp(rawDecision, session)
            }
        } catch (e: Exception) {
            AiDecision(
                sourceTag = "OFFLINE_BLOCKED",
                reply = "AI 服务连接失败（${e.message}）。离线状态下所有申请均无效，请检查网络或 API 配置。",
                action = "none",
            )
        }
    }
}
