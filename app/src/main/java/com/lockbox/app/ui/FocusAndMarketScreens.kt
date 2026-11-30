package com.lockbox.app.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.lockbox.app.core.FateCard
import com.lockbox.app.core.GameCatalog
import com.lockbox.app.core.LockLifecycleState
import com.lockbox.app.core.LockMode
import com.lockbox.app.data.AppStateStore
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun FocusTabScreen(store: AppStateStore, onOpenSub: (SubPage) -> Unit) {
    Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 96.dp)) {
        Text("自律与探索", fontSize = 20.sp, fontWeight = FontWeight.ExtraBold)
        Spacer(Modifier.height(10.dp))
        FocusBanner("防切出专注中心 (${store.dailyFocusCount}/6)", "设定 ${store.focusMinutesSetting} 分钟，切出即判败") { onOpenSub(SubPage.FOCUS_TIMER) }
        FocusBanner("每日命运牌库", "含洗牌动画，纯独立加权随机") { onOpenSub(SubPage.FATE_DRAW) }
        FocusBanner("日常习惯与日程核验", "需通过复盘与算术检查节点") { onOpenSub(SubPage.DAILY_CHECK) }
        FocusBanner("贪婪轮盘（50 币门票）", "5/6 概率翻倍，1/6 踩雷回血") { onOpenSub(SubPage.ROULETTE) }
        FocusBanner("自定义 QTE 核验", "题库共 ${store.qteBank.size} 题") { onOpenSub(SubPage.QTE_CHECK) }
    }
}

@Composable
private fun FocusBanner(title: String, sub: String, onClick: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = Color(0xFF161F33),
        modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp).clickable { onClick() },
    ) {
        Row(modifier = Modifier.padding(16.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(title, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                Text(sub, fontSize = 12.sp, color = Color(0xFF8B9BB8))
            }
            Text("›", fontSize = 20.sp, color = Color(0xFF8B9BB8))
        }
    }
}

@Composable
fun FocusTimerScreen(store: AppStateStore, onBack: () -> Unit) {
    var running by remember { mutableStateOf(false) }
    var secondsLeft by remember { mutableIntStateOf(store.focusMinutesSetting * 60) }
    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(lifecycleOwner, running) {
        val obs = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP && running && store.strictAntiSwitch) {
                running = false
                store.comboMultiplier = 1.0
                store.showToast("检测到切出 App！专注判败并重置连击")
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
                store.dealDamage(if (store.focusMinutesSetting >= 45) 500 else 250, "FOCUS", "防切出专注")
                if (store.dailyFocusCount < 6) {
                    store.dailyFocusCount++
                    store.awardCoins(30, "专注奖励")
                }
                store.showToast("专注完成！")
            }
        }
    }

    Column(modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        SubpageTopBar("防切出专注中心", onBack)
        Surface(shape = RoundedCornerShape(18.dp), color = Color(0xFF161F33), modifier = Modifier.fillMaxWidth()) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(24.dp)) {
                Text("必须等待倒计时结束，切出后台将判败", fontSize = 12.sp, color = Color(0xFF8B9BB8))
                Spacer(Modifier.height(16.dp))
                Text("%02d:%02d".format(secondsLeft / 60, secondsLeft % 60), fontSize = 40.sp, fontWeight = FontWeight.ExtraBold, fontFamily = FontFamily.Monospace)
                Spacer(Modifier.height(16.dp))
                Button(
                    onClick = {
                        if (store.lockState != LockLifecycleState.LOCKED) store.showToast("请先上锁")
                        else { secondsLeft = store.focusMinutesSetting * 60; running = true }
                    },
                    enabled = !running,
                    modifier = Modifier.fillMaxWidth(),
                ) { Text(if (running) "专注进行中..." else "开始 ${store.focusMinutesSetting} 分钟专注") }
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

    Column(modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        SubpageTopBar("每日命运牌库", onBack)
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = Color(0xFF1E293B),
            modifier = Modifier.fillMaxWidth().height(180.dp).graphicsLayer { rotationY = rot },
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center, modifier = Modifier.padding(16.dp)) {
                if (shuffling) Text("正在洗牌...", fontWeight = FontWeight.Bold)
                else if (lastCard != null) {
                    Text("[${lastCard!!.rarity}] ${lastCard!!.name}", fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    Text(lastCard!!.desc, fontSize = 12.sp, color = Color(0xFF8B9BB8))
                } else Text("点击下方按钮抽取命运卡", color = Color(0xFF8B9BB8))
            }
        }
        Spacer(Modifier.height(12.dp))
        Button(
            onClick = {
                if (store.lockState != LockLifecycleState.LOCKED) { store.showToast("请先上锁"); return@Button }
                shuffling = true
                scope.launch {
                    delay(800)
                    shuffling = false
                    val card = GameCatalog.fateDeck.random()
                    lastCard = card
                    if (card.coinsDelta > 0) store.awardCoins(card.coinsDelta, "命运卡")
                    else if (card.hoursDelta < 0) store.dealDamage((kotlin.math.abs(card.hoursDelta) * 200).toInt(), "FATE", card.name)
                    store.showToast("抽到 ${card.name}")
                }
            },
            enabled = !shuffling,
            modifier = Modifier.fillMaxWidth(),
        ) { Text("抽取命运卡") }
    }
}

@Composable
fun DailyCheckScreen(store: AppStateStore, onBack: () -> Unit) {
    var note by remember { mutableStateOf("") }
    var math by remember { mutableStateOf("") }
    Column(modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        SubpageTopBar("检查节点核验", onBack)
        OutlinedTextField(value = note, onValueChange = { note = it }, label = { Text("复盘内容（至少8字）") }, modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(value = math, onValueChange = { math = it }, label = { Text("防误触校验：18 + 27 = ?") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
        Spacer(Modifier.height(12.dp))
        Button(
            onClick = {
                if (note.trim().length < 8) { store.showToast("复盘至少 8 个字"); return@Button }
                if (math.trim() != "45") { store.showToast("算术校验错误"); return@Button }
                store.dealDamage(450, "DAILY", "检查节点打卡")
                if (store.dailyTaskCount < 3) {
                    store.dailyTaskCount++
                    store.awardCoins(60, "日常奖励")
                }
                store.showToast("核验通过")
                onBack()
            },
            modifier = Modifier.fillMaxWidth(),
        ) { Text("提交核验并结算") }
    }
}

@Composable
fun RouletteScreen(store: AppStateStore, onBack: () -> Unit) {
    var result by remember { mutableStateOf("") }
    Column(modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        SubpageTopBar("贪婪轮盘", onBack)
        Button(
            onClick = {
                if (store.coins < 50) { store.showToast("金币不足 50"); return@Button }
                store.coins -= 50
                if ((1..6).random() <= 5) { store.coins += 100; result = "中奖 +100 金币" }
                else { result = "踩雷！" }
            },
            modifier = Modifier.fillMaxWidth(),
        ) { Text("投入 50 币转动轮盘") }
        if (result.isNotEmpty()) Text(result, modifier = Modifier.padding(top = 12.dp), fontWeight = FontWeight.Bold)
    }
}

@Composable
fun QteCheckScreen(store: AppStateStore, onBack: () -> Unit) {
    val q = remember { store.qteBank.randomOrNull() ?: GameCatalog.defaultQteBank.first() }
    var ans by remember { mutableStateOf("") }
    Column(modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        SubpageTopBar("自定义 QTE 核验", onBack)
        Text("题目：${q.question}", fontSize = 16.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(value = ans, onValueChange = { ans = it }, label = { Text("输入正确答案") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
        Spacer(Modifier.height(10.dp))
        Button(onClick = {
            if (ans.trim() == q.answer) {
                store.dealDamage(180, "QTE", "QTE 核验")
                store.awardCoins(25, "QTE 奖励")
                store.showToast("QTE 通过")
                onBack()
            } else store.showToast("答案错误")
        }, modifier = Modifier.fillMaxWidth()) { Text("提交校验") }
    }
}

@Composable
fun MarketTabScreen(store: AppStateStore) {
    var subTab by remember { mutableIntStateOf(0) } // 0=道具, 1=荣誉, 2=背包
    val isEndless = store.session?.mode == LockMode.ENDLESS

    Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 96.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("商店中心", fontSize = 20.sp, fontWeight = FontWeight.ExtraBold)
            Text("${store.coins} 币 | ${store.honorPoints} 荣誉", fontSize = 12.sp, color = Color(0xFFFBBF24))
        }
        Spacer(Modifier.height(10.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("道具商店", "荣誉商店", "背包").forEachIndexed { i, t ->
                Button(
                    onClick = { subTab = i },
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(containerColor = if (subTab == i) MaterialTheme.colorScheme.primary else Color(0xFF1D2842)),
                ) { Text(t, fontSize = 12.sp) }
            }
        }
        Spacer(Modifier.height(12.dp))

        if (subTab == 0) {
            // 卡片 1：常驻基础补给
            Surface(shape = RoundedCornerShape(18.dp), color = Color(0xFF161F33), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text("常驻基础补给", fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(8.dp))
                    GameCatalog.permanentSupplies.forEach { item ->
                        Row(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(item.name, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                                Text(item.desc, fontSize = 11.sp, color = Color(0xFF8B9BB8))
                            }
                            OutlinedButton(onClick = {
                                if (store.coins < item.basePrice) store.showToast("金币不足")
                                else {
                                    store.coins -= item.basePrice
                                    if (item.id == "sup_break") store.executeUnlock("TEMP_BREAK")
                                    else store.inventory[item.name] = (store.inventory[item.name] ?: 0) + 1
                                    store.showToast("已购买 ${item.name}")
                                }
                            }) { Text("${item.basePrice}币", fontSize = 11.sp) }
                        }
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            // 卡片 2：今日黑市货架
            Surface(shape = RoundedCornerShape(18.dp), color = Color(0xFF161F33), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text("今日黑市货架", fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(8.dp))
                    GameCatalog.randomMarketPool.forEach { item ->
                        Row(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(item.name, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                                Text(item.desc, fontSize = 11.sp, color = Color(0xFF8B9BB8))
                            }
                            OutlinedButton(onClick = {
                                if (item.id == "mkt_loan") {
                                    if (store.loanActive) store.showToast("已有未还高利贷")
                                    else { store.loanActive = true; store.coins += 300; store.showToast("借出300币") }
                                } else if (store.coins < item.basePrice) store.showToast("金币不足")
                                else {
                                    store.coins -= item.basePrice
                                    if (item.id == "mkt_adrenaline") { store.adrenalineUntilMs = System.currentTimeMillis() + 6 * 3600_000L; store.adrenalineExtraEarned = 0 }
                                    else store.inventory[item.name] = (store.inventory[item.name] ?: 0) + 1
                                    store.showToast("已购买 ${item.name}")
                                }
                            }) { Text(if (item.basePrice == 0) "触发" else "${item.basePrice}币", fontSize = 11.sp) }
                        }
                    }
                }
            }
            if (isEndless) {
                Spacer(Modifier.height(12.dp))
                Surface(shape = RoundedCornerShape(18.dp), color = Color(0xFF161F33), modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text("无尽模式 30:1 限时释放券", fontWeight = FontWeight.Bold)
                        GameCatalog.releaseVouchers.forEach { v ->
                            Row(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text(v.label, fontSize = 12.sp)
                                OutlinedButton(onClick = {
                                    if (store.freeShards < v.costShards) store.showToast("自由碎片不足")
                                    else { store.freeShards -= v.costShards; store.executeUnlock("TEMP_BREAK") }
                                }) { Text("${v.costShards} 碎片", fontSize = 11.sp) }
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
                            Text(item.name, fontWeight = FontWeight.Bold)
                            Text(item.desc, fontSize = 11.sp, color = Color(0xFF8B9BB8))
                        }
                        Button(onClick = {
                            if (owned) {
                                if (item.category == "称号") store.equippedTitle = item.name.removePrefix("称号：")
                                if (item.category == "外观") store.equippedFrame = item.id
                                store.showToast("已装备 ${item.name}")
                            } else if (store.honorPoints >= item.costHonor) {
                                store.honorPoints -= item.costHonor
                                store.ownedHonorIds.add(item.id)
                                if (item.category == "称号") store.equippedTitle = item.name.removePrefix("称号：")
                                store.showToast("兑换成功")
                            } else store.showToast("荣誉点不足")
                        }) { Text(if (owned) "装备" else "${item.costHonor} 荣誉", fontSize = 11.sp) }
                    }
                }
            }
        } else {
            if (store.inventory.isEmpty()) Text("背包为空", color = Color(0xFF8B9BB8))
            else store.inventory.forEach { (k, v) -> Text("$k x $v", modifier = Modifier.padding(vertical = 4.dp)) }
        }
    }
}
