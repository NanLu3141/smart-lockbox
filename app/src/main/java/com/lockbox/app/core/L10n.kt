package com.lockbox.app.core

import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf

enum class AppLanguage(val code: String, val displayName: String) {
    ZH_CN("zh-CN", "简体中文"),
    ZH_TW("zh-TW", "繁體中文"),
    EN("en", "English");

    companion object {
        fun fromCode(code: String?): AppLanguage = entries.find { it.code == code } ?: ZH_CN
    }
}

val LocalAppLanguage = compositionLocalOf { AppLanguage.ZH_CN }

fun tr(lang: AppLanguage, zhCn: String, zhTw: String, en: String): String = when (lang) {
    AppLanguage.ZH_CN -> zhCn
    AppLanguage.ZH_TW -> zhTw
    AppLanguage.EN -> en
}

@Composable
fun tr(zhCn: String, zhTw: String, en: String): String = tr(LocalAppLanguage.current, zhCn, zhTw, en)

fun LockLifecycleState.localizedLabel(lang: AppLanguage): String = when (this) {
    LockLifecycleState.IDLE -> tr(lang, "待机中", "待機中", "Idle")
    LockLifecycleState.VERIFYING_LOCK -> tr(lang, "闭锁校验中", "閉鎖校驗中", "Verifying Lock")
    LockLifecycleState.LOCKED -> tr(lang, "锁定中", "鎖定中", "Locked")
    LockLifecycleState.TEMP_UNLOCKED -> tr(lang, "临时放风", "臨時放風", "Temp Break")
    LockLifecycleState.UNLOCKABLE -> tr(lang, "可开锁", "可開鎖", "Unlockable")
    LockLifecycleState.SETTLED -> tr(lang, "已结算", "已結算", "Settled")
    LockLifecycleState.DESYNC -> tr(lang, "状态同步中", "狀態同步中", "Syncing")
}

fun LockMode.localizedLabel(lang: AppLanguage): String = when (this) {
    LockMode.SOLO -> tr(lang, "单挑", "單挑", "Solo")
    LockMode.TOWER -> tr(lang, "爬塔", "爬塔", "Tower")
    LockMode.ENDLESS -> tr(lang, "无尽", "無盡", "Endless")
}

fun WardenMode.localizedLabel(lang: AppLanguage): String = when (this) {
    WardenMode.SYSTEM -> tr(lang, "系统模式", "系統模式", "System")
    WardenMode.AI -> tr(lang, "AI 监管", "AI 監管", "AI Warden")
    WardenMode.REMOTE -> tr(lang, "远程控制", "遠端控制", "Remote")
}

fun formatMinutesTextLocalized(totalMinutes: Long, lang: AppLanguage): String {
    val m = totalMinutes.coerceAtLeast(0L)
    val y = m / 525600L
    val remY = m % 525600L
    val d = remY / 1440L
    val h = (remY % 1440L) / 60L
    val min = remY % 60L
    val sb = StringBuilder()
    when (lang) {
        AppLanguage.EN -> {
            if (y > 0) sb.append("${y}y ")
            if (d > 0 || y > 0) sb.append("${d}d ")
            if (h > 0 || d > 0 || y > 0) sb.append("${h}h ")
            sb.append("${min}m")
        }
        AppLanguage.ZH_TW -> {
            if (y > 0) sb.append("${y}年")
            if (d > 0 || y > 0) sb.append("${d}天")
            if (h > 0 || d > 0 || y > 0) sb.append("${h}時")
            sb.append("${min}分")
        }
        AppLanguage.ZH_CN -> {
            if (y > 0) sb.append("${y}年")
            if (d > 0 || y > 0) sb.append("${d}天")
            if (h > 0 || d > 0 || y > 0) sb.append("${h}时")
            sb.append("${min}分")
        }
    }
    return sb.toString()
}
