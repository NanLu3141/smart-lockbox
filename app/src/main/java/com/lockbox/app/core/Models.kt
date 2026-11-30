package com.lockbox.app.core

import androidx.compose.ui.graphics.Color

enum class LockLifecycleState(val label: String) {
    IDLE("待机中"),
    VERIFYING_LOCK("闭锁校验中"),
    LOCKED("锁定中"),
    TEMP_UNLOCKED("临时放风"),
    UNLOCKABLE("可开锁"),
    SETTLED("已结算"),
    DESYNC("状态同步中"),
}

enum class LockMode(val label: String) {
    SOLO("单挑"),
    TOWER("爬塔"),
    ENDLESS("无尽"),
}

enum class WardenMode(val label: String) {
    SYSTEM("系统模式"),
    AI("AI 监管"),
    REMOTE("远程控制"),
}

data class RemotePermissions(
    val allowTimeAdjust: Boolean = true,
    val allowFreeze: Boolean = true,
    val allowUnlock: Boolean = true,
    val dailyMaxAddMinutes: Int = 240,
)

data class BossThemePalette(
    val accent: Color,
    val lockGrad1: Color,
    val lockGrad2: Color,
    val bgTint: Color,
)

data class BossTemplate(
    val id: String,
    val name: String,
    val refHp: Int,
    val weakness: String,
    val weaknessType: String,
    val weaknessBonus: Double,
    val mechanic: String,
    val phaseSkill: String,
    val rewardHonor: Int,
    val rewardFreeShards: Int,
    val titleReward: String,
    val theme: BossThemePalette,
    val isMob: Boolean = false,
    val hasActiveMechanic: Boolean = false,
)

data class MarketItem(
    val id: String,
    val name: String,
    val school: String,
    val basePrice: Int,
    val desc: String,
)

data class FateCard(
    val id: String,
    val name: String,
    val rarity: String,
    val weight: Int,
    val hoursDelta: Double,
    val coinsDelta: Int,
    val effect: String,
    val desc: String,
)

data class ReleaseVoucher(
    val id: String,
    val label: String,
    val hours: Int,
    val costShards: Int,
)

data class HonorItem(
    val id: String,
    val name: String,
    val category: String,
    val costHonor: Int,
    val desc: String,
)

data class AiPersona(
    val personaId: String,
    val name: String,
    val userNickname: String,
    val personalityTraits: String,
    val backstory: String,
    val strictness: Int,
    val greediness: Int,
    val provocationRate: Int,
    val customSystemPrompt: String,
    val isPreset: Boolean = true,
)

data class ScheduleItem(
    val id: String,
    val title: String,
    val targetMinutes: Int,
    val done: Boolean = false,
)

data class QteItem(
    val id: String,
    val question: String,
    val answer: String,
)

data class DiaryEntry(
    val id: String,
    val dateText: String,
    val text: String,
    val sealed: Boolean = true,
)

data class AiChatLog(
    val isUser: Boolean,
    val text: String,
    val sourceTag: String,
    val timeText: String,
    val timestampMs: Long = System.currentTimeMillis(),
)

data class PendingAiGift(
    val wardenName: String,
    val itemName: String,
    val reason: String,
)

data class AiWardenRecordTable(
    val unlockRequestCount: Int = 0,
    val addTimeCount: Int = 0,
    val addTimeTotalMinutes: Int = 0,
    val reduceTimeCount: Int = 0,
    val reduceTimeTotalMinutes: Int = 0,
    val freezeCount: Int = 0,
    val freezeTotalMinutes: Int = 0,
    val rejectCount: Int = 0,
) {
    fun toMarkdownTable(bribeCount: Int): String = """
【本局监管统计表】
| 统计项 | 次数 | 累计时长 |
| --- | --- | --- |
| 申请开锁 | ${unlockRequestCount}次 | - |
| AI加时 | ${addTimeCount}次 | ${addTimeTotalMinutes}分钟 |
| AI减时 | ${reduceTimeCount}次 | ${reduceTimeTotalMinutes}分钟 |
| AI冻结 | ${freezeCount}次 | ${freezeTotalMinutes}分钟 |
| 驳回申请 | ${rejectCount}次 | - |
| 今日贿赂 | ${bribeCount}/2次 | - |
    """.trimIndent()
}

data class LockSession(
    val sessionId: String,
    val mode: LockMode,
    val floor: Int?,
    val wasRandomBoss: Boolean,
    val bossId: String,
    val bossName: String,
    val bossWeakness: String,
    val bossWeaknessType: String,
    val bossWeaknessBonus: Double,
    val bossHpMax: Int,
    val bossHpCurrent: Int,
    val totalBossRegenHp: Int = 0,
    val shieldHp: Int = 0,
    val frozenUntilMs: Long = 0L,
    val baseHours: Double?,
    val maxLockMs: Long?, // null 表示 0（无上限叠加）
    val allowAiUnlock: Boolean,
    val wardenMode: WardenMode = WardenMode.SYSTEM,
    val remoteRoomId: String? = null,
    val remoteControlToken: String? = null,
    val remotePermissions: RemotePermissions = RemotePermissions(),
    val recoveryHint: String,
    val tempUnlockUntilMs: Long = 0L,
    val fogEnabled: Boolean = false,
    val lastIdleCoinBlock: Long = 0L,
    val lastBossRegenHp: Int = 0,
    val earPlugUntilMs: Long = 0L,
    val bossRewardClaimed: Boolean = false,
)

data class KaoyanWord(
    val word: String,
    val meaning: String,
)

object GameCatalog {
    val mobs = listOf(
        BossTemplate(
            id = "mob_01", name = "史莱姆幼体", refHp = 600,
            weakness = "深度专注 (+30%)", weaknessType = "FOCUS", weaknessBonus = 0.3,
            mechanic = "", phaseSkill = "", rewardHonor = 3, rewardFreeShards = 8, titleReward = "史莱姆猎手",
            theme = BossThemePalette(Color(0xFF22C55E), Color(0xFF16A34A), Color(0xFF059669), Color(0xFF0A1C14)),
            isMob = true, hasActiveMechanic = false,
        ),
        BossTemplate(
            id = "mob_02", name = "巡逻哥布林", refHp = 900,
            weakness = "QTE 点名 (+40%)", weaknessType = "QTE", weaknessBonus = 0.4,
            mechanic = "", phaseSkill = "", rewardHonor = 4, rewardFreeShards = 10, titleReward = "巡逻清道夫",
            theme = BossThemePalette(Color(0xFF10B981), Color(0xFF059669), Color(0xFF0D9488), Color(0xFF091A16)),
            isMob = true, hasActiveMechanic = false,
        ),
        BossTemplate(
            id = "mob_03", name = "游荡骷髅兵", refHp = 1200,
            weakness = "运动健康与日常槽 (+50%)", weaknessType = "DAILY", weaknessBonus = 0.5,
            mechanic = "", phaseSkill = "", rewardHonor = 5, rewardFreeShards = 12, titleReward = "碎骨新兵",
            theme = BossThemePalette(Color(0xFF06B6D4), Color(0xFF0284C7), Color(0xFF2563EB), Color(0xFF081726)),
            isMob = true, hasActiveMechanic = false,
        ),
        BossTemplate(
            id = "mob_04", name = "洞穴蝙蝠群", refHp = 1500,
            weakness = "深度专注 (+35%)", weaknessType = "FOCUS", weaknessBonus = 0.35,
            mechanic = "", phaseSkill = "", rewardHonor = 5, rewardFreeShards = 14, titleReward = "夜幕驱散者",
            theme = BossThemePalette(Color(0xFFA855F7), Color(0xFF7E22CE), Color(0xFF6366F1), Color(0xFF150D26)),
            isMob = true, hasActiveMechanic = false,
        ),
        BossTemplate(
            id = "mob_05", name = "铁锈傀儡", refHp = 2000,
            weakness = "运动健康与日常槽 (+50%)", weaknessType = "DAILY", weaknessBonus = 0.5,
            mechanic = "", phaseSkill = "", rewardHonor = 6, rewardFreeShards = 15, titleReward = "拆解工匠",
            theme = BossThemePalette(Color(0xFFF59E0B), Color(0xFFD97706), Color(0xFFEA580C), Color(0xFF1C1308)),
            isMob = true, hasActiveMechanic = false,
        ),
        BossTemplate(
            id = "mob_06", name = "迷途小恶魔", refHp = 2400,
            weakness = "QTE 点名 (+45%)", weaknessType = "QTE", weaknessBonus = 0.45,
            mechanic = "", phaseSkill = "", rewardHonor = 7, rewardFreeShards = 16, titleReward = "契约试炼者",
            theme = BossThemePalette(Color(0xFFF43F5E), Color(0xFFE11D48), Color(0xFFBE123C), Color(0xFF1F0B14)),
            isMob = true, hasActiveMechanic = false,
        ),
        BossTemplate(
            id = "mob_07", name = "苔藓石像鬼", refHp = 2800,
            weakness = "深度专注 (+30%)", weaknessType = "FOCUS", weaknessBonus = 0.3,
            mechanic = "", phaseSkill = "", rewardHonor = 8, rewardFreeShards = 18, titleReward = "石像粉碎者",
            theme = BossThemePalette(Color(0xFF2DD4BF), Color(0xFF0D9488), Color(0xFF0F766E), Color(0xFF071A19)),
            isMob = true, hasActiveMechanic = false,
        ),
        BossTemplate(
            id = "mob_08", name = "幽灵灯笼怪", refHp = 3200,
            weakness = "QTE 点名 (+50%)", weaknessType = "QTE", weaknessBonus = 0.5,
            mechanic = "", phaseSkill = "", rewardHonor = 8, rewardFreeShards = 18, titleReward = "提灯行者",
            theme = BossThemePalette(Color(0xFFC084FC), Color(0xFF9333EA), Color(0xFF7C3AED), Color(0xFF170D26)),
            isMob = true, hasActiveMechanic = false,
        ),
        BossTemplate(
            id = "mob_09", name = "霜狼斥候", refHp = 3600,
            weakness = "运动健康与日常槽 (+50%)", weaknessType = "DAILY", weaknessBonus = 0.5,
            mechanic = "", phaseSkill = "", rewardHonor = 9, rewardFreeShards = 20, titleReward = "寒原追猎者",
            theme = BossThemePalette(Color(0xFF38BDF8), Color(0xFF2563EB), Color(0xFF0EA5E9), Color(0xFF09182C)),
            isMob = true, hasActiveMechanic = false,
        ),
        BossTemplate(
            id = "mob_10", name = "熔岩甲虫", refHp = 4000,
            weakness = "深度专注 (+40%)", weaknessType = "FOCUS", weaknessBonus = 0.4,
            mechanic = "", phaseSkill = "", rewardHonor = 10, rewardFreeShards = 20, titleReward = "甲壳破壁者",
            theme = BossThemePalette(Color(0xFFFB923C), Color(0xFFEA580C), Color(0xFFC2410C), Color(0xFF1F1008)),
            isMob = true, hasActiveMechanic = false,
        ),
    )

    val bosses = listOf(
        BossTemplate(
            id = "boss_01", name = "哥布林斥候", refHp = 4800,
            weakness = "深度专注 (+30%)", weaknessType = "FOCUS", weaknessBonus = 0.3,
            mechanic = "当日清剿：22:00前完成专注+日常可斩杀；超时未杀偷走50币",
            phaseSkill = "无（快节奏入门局）", rewardHonor = 10, rewardFreeShards = 20, titleReward = "斥候克星",
            theme = BossThemePalette(Color(0xFF10B981), Color(0xFF059669), Color(0xFF0D9488), Color(0xFF091A16)),
        ),
        BossTemplate(
            id = "boss_02", name = "地精爆破手", refHp = 14400,
            weakness = "QTE 点名 (+50%)", weaknessType = "QTE", weaknessBonus = 0.5,
            mechanic = "定时炸药：每24h埋弹，需复盘或2次QTE拆弹，否则回血1,440 HP",
            phaseSkill = "无", rewardHonor = 18, rewardFreeShards = 40, titleReward = "拆弹专家",
            theme = BossThemePalette(Color(0xFFF59E0B), Color(0xFFD97706), Color(0xFFEA580C), Color(0xFF1C1308)),
        ),
        BossTemplate(
            id = "boss_03", name = "骸骨骑士", refHp = 33600,
            weakness = "运动健康与日常槽 (+100% 破盾)", weaknessType = "DAILY", weaknessBonus = 1.0,
            mechanic = "骨盾格挡：每48h生成1,500 HP物理骨盾（48h自动碎裂）",
            phaseSkill = "50%血·亡灵冲锋：24h内完成3次深度专注", rewardHonor = 30, rewardFreeShards = 80, titleReward = "破甲重锤",
            theme = BossThemePalette(Color(0xFF06B6D4), Color(0xFF0284C7), Color(0xFF2563EB), Color(0xFF081726)),
        ),
        BossTemplate(
            id = "boss_04", name = "暗影刺客", refHp = 67200,
            weakness = "早起NFC + 黄金时段专注 (+40%)", weaknessType = "FOCUS", weaknessBonus = 0.4,
            mechanic = "暗影偷袭：白天QTE升至3~4次；熬夜触发背刺回血3,000 HP",
            phaseSkill = "50%血·烟雾弹：开启48h分级迷雾", rewardHonor = 45, rewardFreeShards = 120, titleReward = "破影行者",
            theme = BossThemePalette(Color(0xFFA855F7), Color(0xFF7E22CE), Color(0xFF6366F1), Color(0xFF150D26)),
        ),
        BossTemplate(
            id = "boss_05", name = "暴食史莱姆王", refHp = 144000,
            weakness = "高强度深度专注 (+30%)", weaknessType = "FOCUS", weaknessBonus = 0.3,
            mechanic = "腐化泥潭：白天连续5h无专注，自然掉血减半",
            phaseSkill = "50%血·巨型分裂：48h内完成8次专注", rewardHonor = 65, rewardFreeShards = 150, titleReward = "史莱姆清道夫",
            theme = BossThemePalette(Color(0xFF22C55E), Color(0xFF16A34A), Color(0xFF059669), Color(0xFF0A1C14)),
        ),
        BossTemplate(
            id = "boss_06", name = "永冻霜巨人", refHp = 432000,
            weakness = "运动健康与复盘 (+100% 破盾)", weaknessType = "DAILY", weaknessBonus = 1.0,
            mechanic = "冰河壁垒：每72h生成5,000 HP寒冰护盾",
            phaseSkill = "每掉25%血·极寒风暴：进入12h冰冻", rewardHonor = 100, rewardFreeShards = 200, titleReward = "融冰核心",
            theme = BossThemePalette(Color(0xFF38BDF8), Color(0xFF2563EB), Color(0xFF0EA5E9), Color(0xFF09182C)),
        ),
        BossTemplate(
            id = "boss_07", name = "猩红夜魔", refHp = 864000,
            weakness = "黄金时段专注 (+40%)", weaknessType = "FOCUS", weaknessBonus = 0.4,
            mechanic = "鲜血汲取：熬夜回血10,000 HP并清连击",
            phaseSkill = "50%血·血月降临：熬夜红线提前30分钟", rewardHonor = 150, rewardFreeShards = 220, titleReward = "黎明守望者",
            theme = BossThemePalette(Color(0xFFF43F5E), Color(0xFFE11D48), Color(0xFFBE123C), Color(0xFF1F0B14)),
        ),
        BossTemplate(
            id = "boss_08", name = "欺诈魔神", refHp = 1752000,
            weakness = "周度长时攻坚 (10,000 HP 真伤)", weaknessType = "WEEKLY", weaknessBonus = 0.6,
            mechanic = "扭曲时空：自然掉血永久减半",
            phaseSkill = "50%血·迷雾剧场：永久迷雾、扣15 SAN", rewardHonor = 240, rewardFreeShards = 250, titleReward = "千王之王",
            theme = BossThemePalette(Color(0xFFC084FC), Color(0xFF9333EA), Color(0xFF7C3AED), Color(0xFF170D26)),
        ),
        BossTemplate(
            id = "boss_09", name = "终焉古龙·克洛诺斯", refHp = 5256000,
            weakness = "每周槽位弱点轮转 (+50%)", weaknessType = "FOCUS", weaknessBonus = 0.5,
            mechanic = "36管血条 + 深渊暗池 + 龙威（禁用直接减时道具）",
            phaseSkill = "龙息试炼：7天打出30,000自律伤", rewardHonor = 600, rewardFreeShards = 500, titleReward = "弑神者",
            theme = BossThemePalette(Color(0xFFFBBF24), Color(0xFFD97706), Color(0xFFB45309), Color(0xFF1A1409)),
        ),
    )

    val allEnemies: List<BossTemplate> get() = mobs + bosses

    fun findEnemy(id: String): BossTemplate = allEnemies.find { it.id == id } ?: mobs.first()

    val permanentSupplies = listOf(
        MarketItem("sup_xray", "5 秒透视卡", "常驻补给", 80, "迷雾模式下偷看5秒精确剩余时间与血量"),
        MarketItem("sup_break", "临时放风券", "常驻补给", 50, "兑换一次15分钟临时开盒放风"),
        MarketItem("sup_earplug", "免打扰耳塞", "常驻补给", 50, "屏蔽未来6小时内所有突击点名"),
        MarketItem("sup_defrost", "强制解冻剂", "常驻补给", 300, "立刻清除当前冰冻状态"),
    )

    val randomMarketPool = listOf(
        MarketItem("mkt_shield", "免死金牌", "防御与时间", 260, "自动抵消下一次抽卡加时或Boss回血"),
        MarketItem("mkt_cut1h", "时间削减券", "防御与时间", 300, "直接造成 200 HP 真实伤害（古龙局禁用）"),
        MarketItem("mkt_adrenaline", "肾上腺素合剂", "现实与自律", 180, "6小时内专注与日常产币+50%（上限+150币）"),
        MarketItem("mkt_loan", "黑市高利贷", "地下禁品", 0, "0币借出300币，24h还450币（未还禁通关，剩余<24h禁借）"),
        MarketItem("mkt_leave", "特批请假条", "现实与自律", 220, "豁免当日一次违规或熬夜检测"),
        MarketItem("mkt_masochist", "苦肉计契约", "地下禁品", 0, "主动为Boss回血400 HP，立刻换取350币"),
    )

    val fateDeck = listOf(
        FateCard("fate_ssr", "奇迹减时", "SSR", 5, -4.0, 0, "DIRECT_HP", "立刻减时 4.0h（Boss 掉血 800 HP × K）"),
        FateCard("fate_r1", "顺风顺水", "R", 20, -1.5, 0, "DIRECT_HP", "立刻减时 1.5h（Boss 掉血 300 HP × K）"),
        FateCard("fate_r2", "肾上腺素（牌）", "R", 10, -1.0, 0, "SPEED_1_5X", "获得 1.5x 自然掉血流速 2h"),
        FateCard("fate_n1", "意外之财", "N", 15, 0.0, 150, "COINS", "直接获得 150 金币"),
        FateCard("fate_n2", "轻微阻滞", "N", 22, 1.5, 0, "DIRECT_HP", "立刻加时 1.5h（Boss 回血 300 HP × K）"),
        FateCard("fate_sr1", "沉重枷锁", "SR", 8, 4.0, 0, "DIRECT_HP", "立刻加时 4.0h（Boss 回血 800 HP × K）"),
        FateCard("fate_sr2", "绝对零度", "SR", 8, 1.5, 0, "FREEZE_2H", "触发冰冻状态 2h"),
        FateCard("fate_chaos", "混沌规则卡", "特殊", 12, 0.5, 0, "CHAOS", "随机触发混沌效果"),
    )

    val releaseVouchers = listOf(
        ReleaseVoucher("rel_1d", "1 天释放券", 24, 400),
        ReleaseVoucher("rel_3d", "3 天释放券", 72, 1200),
        ReleaseVoucher("rel_7d", "1 周释放券（7天）", 168, 2800),
        ReleaseVoucher("rel_14d", "2 周释放券（14天）", 336, 5600),
        ReleaseVoucher("rel_28d", "4 周释放券（28天）", 672, 11200),
    )

    val honorShopItems = listOf(
        HonorItem("hon_title_1", "称号：钢铁苦行者", "称号", 300, "在个人资料页展示「钢铁苦行者」认证称号"),
        HonorItem("hon_title_2", "称号：时间掌控者", "称号", 600, "在个人资料页展示「时间掌控者」高阶称号"),
        HonorItem("hon_title_3", "称号：弑神者", "称号", 1500, "击败终焉古龙后的传说称号"),
        HonorItem("hon_frame_gold", "流金身份卡框", "外观", 800, "为 LOCKBOX ID 卡片解锁流金边框"),
        HonorItem("hon_frame_cyber", "霓虹故障卡框", "外观", 1000, "为 LOCKBOX ID 卡片解锁赛博边框"),
    )

    val presetPersonas = listOf(
        AiPersona(
            "preset_gentle", "林顾问", "伙伴",
            "温柔、共情、耐心引导、原则性强",
            "前心理咨询师，受聘于自律研究院，以温和坚定的方式陪伴受训者。",
            25, 10, 15,
            "你是一位温柔耐心的自律成长顾问，面对金币贿赂会温和拒绝并鼓励凭实力通关。",
        ),
        AiPersona(
            "preset_cold", "铁面典狱长", "受训者",
            "冷酷、高效、铁面无私、厌恶借口",
            "深渊要塞典狱长，只认契约与数据，从未在贿赂面前动摇过。",
            92, 15, 40,
            "你是一丝不苟的典狱长，说话简短冰冷，小额贿赂一律严词拒绝并没收部分罚金。",
        ),
        AiPersona(
            "preset_chaos", "墨菲斯", "小可怜",
            "古灵精怪、贪财、反复无常、戏谑",
            "黑市走出来的契约恶魔，对软件内金币毫无抵抗力。",
            55, 95, 85,
            "你是极度贪财的混沌恶魔，只要对方送上足够丰厚的软件内金币红包就会放水。",
        ),
    )

    val defaultQteBank = listOf(
        QteItem("qte_1", "37 + 48 = ?", "85"),
        QteItem("qte_2", "14 × 6 = ?", "84"),
        QteItem("qte_3", "125 - 47 = ?", "78"),
    )
}

fun formatMinutesText(totalMinutes: Long): String {
    val m = totalMinutes.coerceAtLeast(0L)
    val y = m / 525600L
    val remY = m % 525600L
    val d = remY / 1440L
    val h = (remY % 1440L) / 60L
    val min = remY % 60L
    val sb = StringBuilder()
    if (y > 0) sb.append("${y}年")
    if (d > 0 || y > 0) sb.append("${d}天")
    if (h > 0 || d > 0 || y > 0) sb.append("${h}时")
    sb.append("${min}分")
    return sb.toString()
}
