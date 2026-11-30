package com.lockbox.app.core

import android.content.Context
import android.provider.Settings
import android.os.SystemClock

data class ClockAnchor(
    val bootCount: Int = 1,
    val lastElapsedRealtimeMs: Long = SystemClock.elapsedRealtime(),
    val lastWallClockMs: Long = System.currentTimeMillis(),
    val accumulatedLockedMs: Long = 0L,
)

/**
 * 多锚点防重启增量计时引擎：
 * 修复 SystemClock.elapsedRealtime() 手机重启后归零的漏洞。
 */
object MonotonicClockEngine {

    fun currentBootCount(context: Context): Int {
        return try {
            Settings.Global.getInt(context.contentResolver, Settings.Global.BOOT_COUNT, 1)
        } catch (_: Exception) {
            1
        }
    }

    fun advance(context: Context, anchor: ClockAnchor): Pair<ClockAnchor, Long> {
        val boot = currentBootCount(context)
        val nowElapsed = SystemClock.elapsedRealtime()
        val nowWall = System.currentTimeMillis()

        val deltaMs = if (boot == anchor.bootCount && nowElapsed >= anchor.lastElapsedRealtimeMs) {
            nowElapsed - anchor.lastElapsedRealtimeMs
        } else {
            // 发生重启：用关机前后墙上时间差值做兜底增量补偿
            (nowWall - anchor.lastWallClockMs).coerceAtLeast(0L)
        }

        val updated = ClockAnchor(
            bootCount = boot,
            lastElapsedRealtimeMs = nowElapsed,
            lastWallClockMs = nowWall,
            accumulatedLockedMs = anchor.accumulatedLockedMs + deltaMs,
        )
        return updated to deltaMs
    }
}
