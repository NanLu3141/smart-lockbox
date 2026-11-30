package com.lockbox.app.remote

import com.lockbox.app.core.LockSession
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

data class RemoteCommand(
    val id: String,
    val action: String,
    val minutes: Int = 0,
    val operatorNote: String = "",
)

object RemotePolicyGuard {
    fun filterAllowed(cmd: RemoteCommand, session: LockSession): RemoteCommand? {
        val perms = session.remotePermissions
        return when (cmd.action) {
            "add_time" -> {
                if (!perms.allowTimeAdjust) return null
                val mins = if (perms.dailyMaxAddMinutes > 0) {
                    cmd.minutes.coerceIn(5, perms.dailyMaxAddMinutes.coerceAtLeast(5))
                } else {
                    cmd.minutes.coerceAtLeast(5)
                }
                val hpNeed = ((mins / 60.0) * 200).toInt()
                val maxRegen = (session.bossHpMax * 0.25).toInt() - session.totalBossRegenHp
                val clampedMins = if (hpNeed > maxRegen) ((maxRegen / 200.0) * 60).toInt().coerceAtLeast(0) else mins
                if (clampedMins <= 0) null else cmd.copy(minutes = clampedMins)
            }
            "reduce_time" -> {
                if (!perms.allowTimeAdjust) return null
                cmd.copy(minutes = cmd.minutes.coerceIn(1, 240))
            }
            "freeze_lock" -> {
                if (!perms.allowFreeze) return null
                cmd.copy(minutes = cmd.minutes.coerceIn(5, 360))
            }
            "unfreeze_lock" -> if (perms.allowFreeze) cmd else null
            "approve_temp_unlock", "unlock_now" -> if (perms.allowUnlock) cmd else null
            else -> null
        }
    }
}

class RemoteControlClient {
    private val client = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(8, TimeUnit.SECONDS)
        .build()

    suspend fun pushSessionState(
        relayUrl: String,
        roomId: String,
        token: String,
        statePayload: JSONObject,
    ): Boolean = withContext(Dispatchers.IO) {
        val base = relayUrl.trim().trimEnd('/')
        if (base.isEmpty()) return@withContext false
        return@withContext try {
            val body = JSONObject().apply {
                put("room", roomId)
                put("token", token)
                put("state", statePayload)
            }
            val req = Request.Builder()
                .url("$base/api/state")
                .post(body.toString().toRequestBody("application/json".toMediaType()))
                .build()
            client.newCall(req).execute().use { it.isSuccessful }
        } catch (_: Exception) {
            false
        }
    }

    suspend fun pollPendingCommands(
        relayUrl: String,
        roomId: String,
        token: String,
    ): List<RemoteCommand> = withContext(Dispatchers.IO) {
        val base = relayUrl.trim().trimEnd('/')
        if (base.isEmpty()) return@withContext emptyList()
        return@withContext try {
            val pollUrl = "$base/api/poll".toHttpUrlOrNull()?.newBuilder()
                ?.addQueryParameter("room", roomId)
                ?.addQueryParameter("token", token)
                ?.build() ?: return@withContext emptyList()
            val req = Request.Builder()
                .url(pollUrl)
                .get()
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use emptyList()
                val raw = resp.body?.string().orEmpty()
                val arr = JSONObject(raw).optJSONArray("commands") ?: JSONArray()
                buildList {
                    for (i in 0 until arr.length()) {
                        val obj = arr.getJSONObject(i)
                        add(
                            RemoteCommand(
                                id = obj.optString("id", ""),
                                action = obj.optString("action", ""),
                                minutes = obj.optInt("minutes", 30),
                                operatorNote = obj.optString("note", ""),
                            )
                        )
                    }
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }
}
