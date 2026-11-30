package com.lockbox.app.ui

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lockbox.app.BuildConfig
import com.lockbox.app.ble.BleConnectionState
import com.lockbox.app.ble.RealBleLockController
import com.lockbox.app.core.AppLanguage
import com.lockbox.app.core.AppUpdateChecker
import com.lockbox.app.core.LockLifecycleState
import com.lockbox.app.core.QteItem
import com.lockbox.app.core.UpdateCheckResult
import com.lockbox.app.core.tr
import com.lockbox.app.data.AppStateStore
import kotlinx.coroutines.launch

@Composable
fun ProfileTabScreen(store: AppStateStore, ble: RealBleLockController, onOpenSub: (SubPage) -> Unit) {
    val mac by ble.connectedMac.collectAsState()
    var editingName by remember { mutableStateOf(false) }
    var nameInput by remember { mutableStateOf(store.userName) }
    val avatarPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) store.saveUserAvatarFromUri(uri)
    }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var checkingUpdate by remember { mutableStateOf(false) }
    var updateResult by remember { mutableStateOf<UpdateCheckResult?>(null) }

    Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 96.dp)) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = Color.Transparent,
            modifier = Modifier
                .fillMaxWidth()
                .background(Brush.linearGradient(listOf(Color(0xFF1E293B), Color(0xFF312E81))), RoundedCornerShape(20.dp)),
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("LOCKBOX ID", fontSize = 11.sp, color = Color(0xFF8B9BB8), fontWeight = FontWeight.Bold)
                    Row {
                        TextButton(onClick = { avatarPicker.launch("image/*") }) { Text("更换头像") }
                        TextButton(onClick = { editingName = !editingName }) { Text(if (editingName) "取消" else "编辑名称") }
                    }
                }
                if (editingName) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(value = nameInput, onValueChange = { nameInput = it }, modifier = Modifier.weight(1f), singleLine = true)
                        Spacer(Modifier.width(8.dp))
                        Button(onClick = { store.saveUserProfile(nameInput); editingName = false }) { Text("保存") }
                    }
                } else {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        UserAvatarCircle(store.userAvatarPath, 48)
                        Column {
                            Text("${store.userName} ${if (store.equippedTitle.isNotEmpty()) "[${store.equippedTitle}]" else ""}", fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
                            Text("绑定设备: ${store.boundDeviceMac ?: "未绑定"}", fontSize = 12.sp, color = Color(0xFF8B9BB8))
                        }
                    }
                }
                Spacer(Modifier.height(6.dp))
                Text("荣誉点: ${store.honorPoints} | AI: ${store.activePersona().name}", fontSize = 12.sp, color = Color(0xFF2DD4BF))
            }
        }

        Spacer(Modifier.height(12.dp))
        ProfileMenuRow(tr("AI 监管聊天室", "AI 監管聊天室", "AI Warden Chat"), tr("所有申请须经在线 AI 审核同意，离线无效", "所有申請須經線上 AI 審核同意，離線無效", "Requests require online AI approval")) { onOpenSub(SubPage.AI_CHAT) }
        ProfileMenuRow(tr("AI 性格、背景故事与 API 设置", "AI 性格、背景故事與 API 設定", "AI Persona & API Settings"), tr("锁局中人设锁定，仅可修改 API 与模型", "鎖局中人設鎖定，僅可修改 API 與模型", "Persona locked during session; API editable")) { onOpenSub(SubPage.AI_SETTINGS) }
        ProfileMenuRow(tr("蓝牙设备扫描与解锁码", "藍牙裝置掃描與解鎖碼", "BLE Scan & Recovery Code"), tr("扫描 KS-CB 设备、查看电量与解锁码应急通道", "掃描 KS-CB 裝置、查看電量與解鎖碼應急通道", "Scan KS-CB, battery & emergency code")) { onOpenSub(SubPage.BLE_SCAN) }
        ProfileMenuRow(tr("语言、界面配色、专注与远程设置", "語言、介面配色、專注與遠端設定", "Language, Theme, Focus & Remote"), tr("切换语言、自定义主题配色、远程中转与 QTE 题库", "切換語言、自訂主題配色、遠端中轉與 QTE 題庫", "Language, theme colors, relay & QTE bank")) { onOpenSub(SubPage.GENERAL_SETTINGS) }
        val editionText = if (BuildConfig.ENABLE_KAOYAN_VOCAB) tr("考研版", "考研版", "Kaoyan") else tr("通用版", "通用版", "Standard")
        ProfileMenuRow(
            title = if (checkingUpdate) tr("正在检查更新...", "正在檢查更新...", "Checking for updates...") else tr("检查应用更新", "檢查應用更新", "Check for Updates"),
            sub = "${tr("当前版本", "目前版本", "Version")} v${BuildConfig.VERSION_NAME} ($editionText) · NanLu3141/smart-lockbox",
        ) {
            if (!checkingUpdate) {
                checkingUpdate = true
                scope.launch {
                    updateResult = AppUpdateChecker.checkLatestUpdate(
                        currentVersion = BuildConfig.VERSION_NAME,
                        isKaoyanEdition = BuildConfig.ENABLE_KAOYAN_VOCAB,
                    )
                    checkingUpdate = false
                }
            }
        }
    }

    updateResult?.let { res ->
        AlertDialog(
            onDismissRequest = { updateResult = null },
            containerColor = Color(0xFF161F33),
            title = { Text(tr("版本更新检测", "版本更新檢測", "Update Check"), color = Color.White, fontWeight = FontWeight.Bold) },
            text = { Text(res.message, color = Color(0xFFCBD5E1), fontSize = 13.sp) },
            confirmButton = {
                res.downloadUrl?.let { dlUrl ->
                    Button(onClick = {
                        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(dlUrl)).apply {
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                        context.startActivity(intent)
                        updateResult = null
                    }) { Text(if (res.hasUpdate) tr("前往下载", "前往下載", "Download") else tr("打开 GitHub", "打開 GitHub", "Open GitHub")) }
                }
            },
            dismissButton = {
                TextButton(onClick = { updateResult = null }) { Text(tr("关闭", "關閉", "Close")) }
            },
        )
    }
}

@Composable
private fun ProfileMenuRow(title: String, sub: String, onClick: () -> Unit) {
    Surface(shape = RoundedCornerShape(16.dp), color = Color(0xFF161F33), modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp).clickable { onClick() }) {
        Row(modifier = Modifier.padding(14.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(title, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                Text(sub, fontSize = 11.sp, color = Color(0xFF8B9BB8))
            }
            Text("›", fontSize = 20.sp, color = Color(0xFF8B9BB8))
        }
    }
}

@Composable
fun AiChatScreen(store: AppStateStore, onOpenSettings: () -> Unit, onBack: () -> Unit) {
    var input by remember { mutableStateOf("") }
    var showTable by remember { mutableStateOf(true) }
    var pendingBribeConfirm by remember { mutableStateOf<Pair<String, Int>?>(null) }
    val p = store.activePersona()
    val rec = store.aiRecordTable
    val memCount = store.aiLogs.count {
        it.sourceTag != "SYSTEM" &&
            it.sourceTag != "EVENT" &&
            it.sourceTag != "离线" &&
            !it.sourceTag.startsWith("OFFLINE_BLOCKED")
    }.coerceAtMost(30)
    val listState = rememberLazyListState()

    LaunchedEffect(store.apiBaseUrl, store.apiModel, store.apiKey) {
        store.checkAiOnlineStatus()
    }

    LaunchedEffect(store.aiLogs.size) {
        if (store.aiLogs.isNotEmpty()) {
            listState.animateScrollToItem(store.aiLogs.lastIndex)
        }
    }

    val (statusLabel, statusColor) = when (store.aiOnlineState) {
        "CHECKING" -> "checking · 正在检测连接..." to Color(0xFFFBBF24)
        "ONLINE" -> "online · 实时连通 · 记忆 ${memCount}/30 条" to Color(0xFF2DD4BF)
        "OFFLINE" -> "offline · 连接失败（点此重测）" to Color(0xFFF87171)
        else -> "offline · 未配置 API（点此刷新）" to Color(0xFFF87171)
    }

    Column(modifier = Modifier.fillMaxSize().background(Color(0xFF0E1621)).padding(horizontal = 12.dp, vertical = 8.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                TextButton(onClick = onBack) { Text("‹ 返回") }
                Column(modifier = Modifier.weight(1f).clickable { store.checkAiOnlineStatus() }) {
                    Text(p.name, fontWeight = FontWeight.Bold, fontSize = 15.sp, maxLines = 1)
                    Text(statusLabel, fontSize = 10.sp, color = statusColor, maxLines = 1)
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = { store.clearAiChatLogs() }) {
                    Text("清空", fontSize = 11.sp, color = Color(0xFF94A3B8))
                }
                OutlinedButton(onClick = onOpenSettings) { Text("API设置", fontSize = 11.sp) }
            }
        }

        Surface(
            shape = RoundedCornerShape(12.dp),
            color = Color(0xFF162235),
            modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
        ) {
            Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        "本局监管档案表（AI 实时可见）",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF38BDF8),
                        modifier = Modifier.weight(1f).clickable { showTable = !showTable },
                    )
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            "清空对话",
                            fontSize = 11.sp,
                            color = Color(0xFF94A3B8),
                            modifier = Modifier.clickable { store.clearAiChatLogs() },
                        )
                        Text(
                            if (showTable) "收起 ▲" else "展开 ▼",
                            fontSize = 11.sp,
                            color = Color(0xFF94A3B8),
                            modifier = Modifier.clickable { showTable = !showTable },
                        )
                    }
                }
                if (showTable) {
                    Spacer(Modifier.height(6.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("申请开锁：${rec.unlockRequestCount} 次", fontSize = 11.sp, color = Color(0xFFE2E8F0))
                        Text("驳回申请：${rec.rejectCount} 次", fontSize = 11.sp, color = Color(0xFFFCA5A5))
                    }
                    Spacer(Modifier.height(3.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("AI加时：${rec.addTimeCount} 次 / ${rec.addTimeTotalMinutes}m", fontSize = 11.sp, color = Color(0xFFFBBF24))
                        Text("AI冻结：${rec.freezeCount} 次 / ${rec.freezeTotalMinutes}m", fontSize = 11.sp, color = Color(0xFF7DD3FC))
                    }
                    Spacer(Modifier.height(3.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("AI减时：${rec.reduceTimeCount} 次 / ${rec.reduceTimeTotalMinutes}m", fontSize = 11.sp, color = Color(0xFF2DD4BF))
                        Text("今日贿赂：${store.dailyBribeCount}/2 次", fontSize = 11.sp, color = Color(0xFFCBD5E1))
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "长期记忆：${store.aiLongTermMemories.size} 条（永久） · 短期对话：7天自动清理",
                        fontSize = 10.sp,
                        color = Color(0xFF94A3B8),
                    )
                }
            }
        }

        LazyColumn(state = listState, modifier = Modifier.weight(1f).fillMaxWidth().padding(vertical = 8.dp)) {
            items(store.aiLogs) { msg ->
                if (msg.sourceTag == "EVENT" || msg.sourceTag == "SYSTEM") {
                    Box(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = Color(0x881E293B),
                        ) {
                            Text(
                                text = "${msg.text} · ${msg.timeText}",
                                fontSize = 11.sp,
                                color = Color(0xFFCBD5E1),
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                            )
                        }
                    }
                } else {
                    Box(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                        contentAlignment = if (msg.isUser) Alignment.CenterEnd else Alignment.CenterStart,
                    ) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (msg.isUser) Color(0xFF2B5278) else Color(0xFF182533),
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Text(msg.text, fontSize = 13.sp, color = Color.White)
                                Text("${msg.sourceTag} · ${msg.timeText}", fontSize = 10.sp, color = Color.White.copy(alpha = 0.55f))
                            }
                        }
                    }
                }
            }
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = input,
                onValueChange = { input = it },
                placeholder = { Text(tr("输入监管申请或自然语言对话...", "輸入監管申請或自然語言對話...", "Message or request in natural language...")) },
                modifier = Modifier.weight(1f),
                singleLine = true,
            )
            Spacer(Modifier.width(6.dp))
            Button(
                enabled = !store.isAiSending,
                onClick = {
                    if (input.isNotBlank()) {
                        val detected = store.detectBribeAmount(input)
                        if (detected != null) {
                            pendingBribeConfirm = input to detected
                        } else {
                            store.sendToAi(input)
                            input = ""
                        }
                    }
                },
            ) { Text(if (store.isAiSending) tr("发送中", "發送中", "Sending") else tr("发送", "發送", "Send")) }
        }
    }

    pendingBribeConfirm?.let { (msgText, amt) ->
        AlertDialog(
            onDismissRequest = { pendingBribeConfirm = null },
            containerColor = Color(0xFF161F33),
            title = { Text("确认发起金币行贿", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp) },
            text = {
                Text(
                    "检测到你想向 ${p.name} 行贿 $amt 金币（当前余额：${store.coins} 金币）。\n\n是否确认按行贿申请发送？（若不想扣费，可选择「仅作普通对话」）",
                    color = Color(0xFFCBD5E1),
                    fontSize = 13.sp,
                )
            },
            confirmButton = {
                Button(onClick = {
                    pendingBribeConfirm = null
                    store.sendToAi(msgText, bribeCoins = amt, bribeGoal = "对话行贿", bribePlea = msgText)
                    input = ""
                }) { Text("确认行贿") }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    TextButton(onClick = {
                        pendingBribeConfirm = null
                        store.sendToAi(msgText, skipBribeDetect = true)
                        input = ""
                    }) { Text("仅作普通对话") }
                    TextButton(onClick = { pendingBribeConfirm = null }) { Text("取消") }
                }
            },
        )
    }

    store.pendingAiGift?.let { gift ->
        AlertDialog(
            onDismissRequest = { },
            containerColor = Color(0xFF161F33),
            title = { Text("${gift.wardenName} 赠送了道具", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("获得道具：「${gift.itemName}」", color = Color(0xFF2DD4BF), fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    Text("领取后将直接放入你的「商店 → 背包」中。", color = Color(0xFFCBD5E1), fontSize = 12.sp)
                }
            },
            confirmButton = {
                Button(onClick = { store.claimPendingAiGift() }) { Text("立即领取") }
            },
        )
    }
}

@Composable
fun AiSettingsScreen(store: AppStateStore, onBack: () -> Unit) {
    val p = store.activePersona()
    val locked = store.lockState != LockLifecycleState.IDLE && store.lockState != LockLifecycleState.SETTLED

    var name by remember(p) { mutableStateOf(p.name) }
    var nick by remember(p) { mutableStateOf(p.userNickname) }
    var traits by remember(p) { mutableStateOf(p.personalityTraits) }
    var backstory by remember(p) { mutableStateOf(p.backstory) }
    var prompt by remember(p) { mutableStateOf(p.customSystemPrompt) }
    var strictness by remember(p) { mutableFloatStateOf(p.strictness.toFloat()) }

    var url by remember { mutableStateOf(store.apiBaseUrl) }
    var model by remember { mutableStateOf(store.apiModel) }
    var key by remember { mutableStateOf(store.apiKey) }
    var testingApi by remember { mutableStateOf(false) }
    var testOk by remember { mutableStateOf<Boolean?>(null) }
    var testResult by remember { mutableStateOf("") }

    Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 96.dp)) {
        SubpageTopBar("AI 监管与模型设置", onBack)
        Text(if (locked) "锁局中：人设已锁定不可修改" else "上锁前可自由定制人设", fontSize = 12.sp, color = Color(0xFFFBBF24))
        Spacer(Modifier.height(6.dp))
        OutlinedTextField(value = name, onValueChange = { name = it }, enabled = !locked, label = { Text("AI 名称") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = nick, onValueChange = { nick = it }, enabled = !locked, label = { Text("对你的称呼") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = traits, onValueChange = { traits = it }, enabled = !locked, label = { Text("性格特征") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = backstory, onValueChange = { backstory = it }, enabled = !locked, label = { Text("背景故事") }, modifier = Modifier.fillMaxWidth())
        Text("严苛度: ${strictness.toInt()}", fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp))
        Slider(value = strictness, onValueChange = { strictness = it }, valueRange = 0f..100f, enabled = !locked)
        OutlinedTextField(value = prompt, onValueChange = { prompt = it }, enabled = !locked, label = { Text("自定义 System Prompt") }, modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(enabled = !locked, onClick = {
                store.updatePersona(p.copy(name = name, userNickname = nick, personalityTraits = traits, backstory = backstory, strictness = strictness.toInt(), customSystemPrompt = prompt))
            }) { Text("保存人设") }
            OutlinedButton(enabled = !locked, onClick = { store.cloneCurrentPersona() }) { Text("克隆人设") }
        }

        Spacer(Modifier.height(16.dp))
        Text("API 与模型配置（锁局中也可修改 · 分行填写）", fontWeight = FontWeight.Bold)
        OutlinedTextField(value = url, onValueChange = { url = it }, label = { Text("接口地址 (Base URL)") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
        Spacer(Modifier.height(6.dp))
        OutlinedTextField(value = model, onValueChange = { model = it }, label = { Text("模型名称 (Model)") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
        Spacer(Modifier.height(6.dp))
        OutlinedTextField(value = key, onValueChange = { key = it }, label = { Text("密钥 (API Key)") }, visualTransformation = PasswordVisualTransformation(), modifier = Modifier.fillMaxWidth(), singleLine = true)
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            Button(
                onClick = { store.saveApiConfig(url, model, key) },
                modifier = Modifier.weight(1f),
            ) { Text("保存 API 与模型") }
            OutlinedButton(
                enabled = !testingApi,
                onClick = {
                    store.saveApiConfig(url, model, key)
                    testingApi = true
                    testResult = "正在连接测试，请稍候..."
                    testOk = null
                    store.testApiConfig(url, model, key) { ok, msg ->
                        testingApi = false
                        testOk = ok
                        testResult = msg
                    }
                },
                modifier = Modifier.weight(1f),
            ) { Text(if (testingApi) "检测中..." else "测试连接") }
        }
        if (testResult.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = Color(0xFF161F33),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = testResult,
                    fontSize = 12.sp,
                    color = when (testOk) {
                        true -> Color(0xFF2DD4BF)
                        false -> Color(0xFFF87171)
                        null -> Color(0xFFCBD5E1)
                    },
                    modifier = Modifier.padding(12.dp),
                )
            }
        }

        Spacer(Modifier.height(16.dp))
        Text("AI 长期记忆（永久保存，不随 7 天清理）", fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(6.dp))
        var memoryInput by remember { mutableStateOf("") }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = memoryInput,
                onValueChange = { memoryInput = it },
                label = { Text("输入希望 AI 永久记住的设定或约定") },
                modifier = Modifier.weight(1f),
            )
            Button(onClick = {
                if (memoryInput.isNotBlank()) {
                    store.addLongTermMemory(memoryInput)
                    memoryInput = ""
                }
            }) { Text("添加") }
        }
        Spacer(Modifier.height(6.dp))
        if (store.aiLongTermMemories.isEmpty()) {
            Text("暂无长期记忆", fontSize = 12.sp, color = Color(0xFF94A3B8))
        } else {
            store.aiLongTermMemories.forEachIndexed { idx, mem ->
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = Color(0xFF161F33),
                    modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("• $mem", fontSize = 12.sp, color = Color.White, modifier = Modifier.weight(1f))
                        TextButton(onClick = { store.removeLongTermMemory(idx) }) {
                            Text("删除", fontSize = 11.sp, color = Color(0xFF94A3B8))
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun BleScanScreen(store: AppStateStore, ble: RealBleLockController, onBack: () -> Unit) {
    val bleState by ble.connectionState.collectAsState()
    val devices by ble.scannedDevices.collectAsState()
    val mac by ble.connectedMac.collectAsState()
    val connName by ble.connectedDeviceName.collectAsState()
    val battery by ble.batteryLevel.collectAsState()
    val log by ble.lastLog.collectAsState()
    val scope = rememberCoroutineScope()
    var unlockCodeInput by remember { mutableStateOf("") }
    val isBoundToCurrent = mac != null && store.boundDeviceMac == mac
    val isUnlockedState = store.lockState == LockLifecycleState.IDLE || store.lockState == LockLifecycleState.SETTLED

    Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 28.dp)) {
        SubpageTopBar("蓝牙设备扫描与绑定", onBack)
        Surface(shape = RoundedCornerShape(16.dp), color = Color(0xFF161F33), modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(14.dp)) {
                Text("连接状态：${bleState.name} | 当前 MAC: ${mac ?: "未连接"}", fontWeight = FontWeight.Bold)
                Text(
                    "绑定状态：${if (store.boundDeviceMac != null) "已绑定 ${store.boundDeviceName ?: ""} (${store.boundDeviceMac})" else "未绑定 — 请先连接并测试后绑定"}",
                    fontSize = 12.sp,
                    color = if (store.boundDeviceMac != null) Color(0xFF2DD4BF) else Color(0xFFFBBF24),
                )
                Text("实时电量：${battery?.let { "${it}%" } ?: "--%"}", fontSize = 12.sp, color = Color(0xFF94A3B8))
                Text(log, fontSize = 11.sp, color = Color(0xFF8B9BB8), modifier = Modifier.padding(top = 4.dp))
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { ble.startScan() }, enabled = bleState != BleConnectionState.SCANNING, modifier = Modifier.weight(1f)) {
                        Text(if (bleState == BleConnectionState.SCANNING) "扫描中..." else "扫描 KS-CB")
                    }
                    OutlinedButton(onClick = { scope.launch { ble.readBattery() } }) { Text("读电量") }
                    OutlinedButton(onClick = { ble.disconnect() }) { Text("断开") }
                }
                if (store.boundDeviceMac != null && isUnlockedState) {
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(onClick = { store.unbindDevice() }, modifier = Modifier.fillMaxWidth()) {
                        Text("解除设备绑定")
                    }
                }
            }
        }

        // 仅在「已连接」且「尚未绑定」时允许首次硬件测试，绑定后测试入口彻底消失
        if (bleState == BleConnectionState.READY && mac != null && !isBoundToCurrent && store.boundDeviceMac == null) {
            Spacer(Modifier.height(10.dp))
            Surface(shape = RoundedCornerShape(16.dp), color = Color(0xFF1E293B), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text("首次连接硬件测试与绑定", fontWeight = FontWeight.Bold, color = Color(0xFFFBBF24))
                    Text("请先测试开锁/闭锁确认硬件响应正常，点击绑定后将关闭测试按钮以防作弊。", fontSize = 11.sp, color = Color(0xFFCBD5E1))
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { scope.launch { ble.sendUnlock() } }, modifier = Modifier.weight(1f)) { Text("测试开锁") }
                        OutlinedButton(onClick = { scope.launch { ble.sendLock() } }, modifier = Modifier.weight(1f)) { Text("测试闭锁") }
                    }
                    Spacer(Modifier.height(8.dp))
                    Button(
                        onClick = { store.bindCurrentDevice(mac!!, connName ?: "KS-CB") },
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text("测试正常，确认绑定此锁盒") }
                }
            }
        }

        Spacer(Modifier.height(10.dp))
        devices.forEach { dev ->
            Surface(shape = RoundedCornerShape(14.dp), color = Color(0xFF161F33), modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp)) {
                Row(modifier = Modifier.padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column {
                        Text(dev.name, fontWeight = FontWeight.Bold)
                        Text("${dev.macAddress} · ${dev.rssi} dBm", fontSize = 11.sp, color = Color(0xFF8B9BB8))
                    }
                    Button(onClick = { ble.connect(dev.device) }) { Text("直连") }
                }
            }
        }

        Spacer(Modifier.height(12.dp))
        OutlinedTextField(value = unlockCodeInput, onValueChange = { unlockCodeInput = it }, label = { Text("16 位解锁码应急强开") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
        Spacer(Modifier.height(6.dp))
        Button(
            onClick = { store.executeUnlock("ORPHAN_RECOVERY", unlockCodeInput) },
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626)),
            modifier = Modifier.fillMaxWidth(),
        ) { Text("解锁码强开") }
    }
}

@Composable
fun GeneralSettingsScreen(store: AppStateStore, onBack: () -> Unit) {
    var minsStr by remember { mutableStateOf(store.focusMinutesSetting.toString()) }
    var relayUrlStr by remember { mutableStateOf(store.remoteRelayUrl) }
    var themeEnabled by remember { mutableStateOf(store.customThemeEnabled) }
    var accentHex by remember { mutableStateOf(store.customAccentHex) }
    var lock1Hex by remember { mutableStateOf(store.customLockGrad1Hex) }
    var lock2Hex by remember { mutableStateOf(store.customLockGrad2Hex) }
    var bgHex by remember { mutableStateOf(store.customBgTintHex) }
    var newQ by remember { mutableStateOf("") }
    var newA by remember { mutableStateOf("") }

    val colorPresets = listOf(
        Triple("珊瑚粉", "#F43F5E", "#2563EB" to "#0EA5E9"),
        Triple("翡翠绿", "#10B981", "#059669" to "#0D9488"),
        Triple("电光蓝", "#38BDF8", "#2563EB" to "#0EA5E9"),
        Triple("暗夜紫", "#A855F7", "#7E22CE" to "#6366F1"),
        Triple("琥珀金", "#FBBF24", "#D97706" to "#B45309"),
        Triple("猩红月", "#E11D48", "#BE123C" to "#881337"),
    )

    Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 96.dp)) {
        SubpageTopBar(tr("语言、界面配色、专注与远程设置", "語言、介面配色、專注與遠端設定", "Language, Theme, Focus & Remote"), onBack)

        Text(tr("应用语言 / Language", "應用語言 / Language", "App Language"), fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(6.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AppLanguage.entries.forEach { langOpt ->
                val sel = store.appLanguage == langOpt
                Button(
                    onClick = { store.saveAppLanguage(langOpt) },
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (sel) Color(0xFF2563EB) else Color(0xFF1D2842),
                        contentColor = Color.White,
                    ),
                ) { Text(langOpt.displayName, fontSize = 12.sp, color = Color.White) }
            }
        }
        Spacer(Modifier.height(14.dp))

        Text(tr("界面主题颜色自定义", "介面主題顏色自訂", "Custom Theme Colors"), fontWeight = FontWeight.Bold)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(checked = themeEnabled, onCheckedChange = { themeEnabled = it })
            Text("启用自定义配色（关闭则随 Boss 动态切换）", fontSize = 12.sp)
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            colorPresets.forEach { (label, acc, grads) ->
                val bgColor = try { Color(android.graphics.Color.parseColor(acc)) } catch (_: Exception) { Color(0xFFF43F5E) }
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.weight(1f).clickable {
                        themeEnabled = true
                        accentHex = acc
                        lock1Hex = grads.first
                        lock2Hex = grads.second
                    },
                ) {
                    Box(modifier = Modifier.size(28.dp).clip(CircleShape).background(bgColor))
                    Text(label, fontSize = 9.sp, color = Color(0xFF94A3B8))
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(value = accentHex, onValueChange = { accentHex = it }, label = { Text("主强调色") }, modifier = Modifier.weight(1f), singleLine = true)
            OutlinedTextField(value = bgHex, onValueChange = { bgHex = it }, label = { Text("背景色调") }, modifier = Modifier.weight(1f), singleLine = true)
        }
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(value = lock1Hex, onValueChange = { lock1Hex = it }, label = { Text("锁卡渐变1") }, modifier = Modifier.weight(1f), singleLine = true)
            OutlinedTextField(value = lock2Hex, onValueChange = { lock2Hex = it }, label = { Text("锁卡渐变2") }, modifier = Modifier.weight(1f), singleLine = true)
        }
        Spacer(Modifier.height(8.dp))
        Button(onClick = { store.saveCustomTheme(themeEnabled, accentHex, lock1Hex, lock2Hex, bgHex) }) { Text("保存界面配色") }

        Spacer(Modifier.height(14.dp))
        Text("远程控制中转服务器 (Cloudflare Worker URL)", fontWeight = FontWeight.Bold)
        OutlinedTextField(
            value = relayUrlStr,
            onValueChange = { relayUrlStr = it },
            label = { Text("例如 https://lockbox-relay.xxx.workers.dev") },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
        )
        Spacer(Modifier.height(6.dp))
        Button(onClick = { store.saveRemoteRelayUrl(relayUrlStr) }) { Text("保存远程中转地址") }

        Spacer(Modifier.height(14.dp))
        OutlinedTextField(value = minsStr, onValueChange = { minsStr = it.filter { c -> c.isDigit() } }, label = { Text(tr("单次专注时长（分钟）", "單次專注時長（分鐘）", "Focus duration (minutes)")) }, modifier = Modifier.fillMaxWidth(), singleLine = true)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(checked = store.strictAntiSwitch, onCheckedChange = {
                store.strictAntiSwitch = it
                store.persistCoreState()
            })
            Text(tr("开启切出后台判败惩罚", "開啟切出背景判敗懲罰", "Enable anti-switch failure penalty"), fontSize = 12.sp)
        }
        val focusSavedMsg = tr("专注设置已保存", "專注設定已儲存", "Focus settings saved")
        Button(onClick = {
            store.focusMinutesSetting = (minsStr.toIntOrNull() ?: 25).coerceIn(1, 180)
            store.persistCoreState()
            store.showToast(focusSavedMsg)
        }) { Text(tr("保存专注设置", "儲存專注設定", "Save Focus Settings")) }

        Spacer(Modifier.height(14.dp))
        Text(tr("自定义 QTE 题库 (${store.qteBank.size} 题)", "自訂 QTE 題庫 (${store.qteBank.size} 題)", "Custom QTE Bank (${store.qteBank.size})"), fontWeight = FontWeight.Bold)
        store.qteBank.forEach { q ->
            Row(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("${q.question} -> ${q.answer}", fontSize = 12.sp)
                if (store.qteBank.size > 1) {
                    TextButton(onClick = {
                        store.qteBank.remove(q)
                        store.persistCoreState()
                    }) { Text(tr("删除", "刪除", "Delete"), color = Color(0xFFF87171)) }
                }
            }
        }
        OutlinedTextField(value = newQ, onValueChange = { newQ = it }, label = { Text(tr("新题目", "新題目", "New Question")) }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = newA, onValueChange = { newA = it }, label = { Text(tr("对应答案", "對應答案", "Answer")) }, modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(8.dp))
        OutlinedButton(onClick = {
            if (newQ.isNotBlank() && newA.isNotBlank()) {
                store.qteBank.add(QteItem("qte_${System.currentTimeMillis()}", newQ.trim(), newA.trim()))
                store.persistCoreState()
                newQ = ""; newA = ""
            }
        }) { Text(tr("+ 添加 QTE 题目", "+ 新增 QTE 題目", "+ Add QTE Question")) }

        Spacer(Modifier.height(16.dp))
        Text("后台保活服务（默认关闭）", fontWeight = FontWeight.Bold)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(checked = store.keepAliveEnabled, onCheckedChange = { store.updateKeepAlive(it) })
            Text("开启常驻通知栏保活（远程控制或后台稳定计时时可手动开启）", fontSize = 12.sp)
        }

        Spacer(Modifier.height(16.dp))
        Text("存储与缓存管理", fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(
                onClick = { store.clearAppCache() },
                modifier = Modifier.weight(1f),
            ) { Text("清除应用缓存", fontSize = 12.sp) }
            OutlinedButton(
                onClick = { store.clearAiChatLogs() },
                modifier = Modifier.weight(1f),
            ) { Text("清理 AI 对话 (${store.aiLogs.size})", fontSize = 12.sp) }
        }

        Spacer(Modifier.height(16.dp))
        val context = LocalContext.current
        val scope = rememberCoroutineScope()
        var checkingUpdate by remember { mutableStateOf(false) }
        var updateResult by remember { mutableStateOf<UpdateCheckResult?>(null) }
        val editionLabel = if (BuildConfig.ENABLE_KAOYAN_VOCAB) "考研版" else "通用版"
        Text("应用版本与更新检测", fontWeight = FontWeight.Bold)
        Text(
            "当前版本：v${BuildConfig.VERSION_NAME} ($editionLabel) · NanLu3141/smart-lockbox",
            fontSize = 11.sp,
            color = Color(0xFF94A3B8),
        )
        Spacer(Modifier.height(6.dp))
        Button(
            enabled = !checkingUpdate,
            onClick = {
                checkingUpdate = true
                scope.launch {
                    updateResult = AppUpdateChecker.checkLatestUpdate(
                        currentVersion = BuildConfig.VERSION_NAME,
                        isKaoyanEdition = BuildConfig.ENABLE_KAOYAN_VOCAB,
                    )
                    checkingUpdate = false
                }
            },
            modifier = Modifier.fillMaxWidth(),
        ) { Text(if (checkingUpdate) "检测中..." else "手动检测更新") }
        updateResult?.let { res ->
            Spacer(Modifier.height(8.dp))
            Surface(shape = RoundedCornerShape(12.dp), color = Color(0xFF161F33), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text(
                        res.message,
                        fontSize = 12.sp,
                        color = if (res.hasUpdate) Color(0xFF2DD4BF) else Color(0xFFCBD5E1),
                    )
                    res.downloadUrl?.let { dlUrl ->
                        Spacer(Modifier.height(8.dp))
                        OutlinedButton(
                            onClick = {
                                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(dlUrl)).apply {
                                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                }
                                context.startActivity(intent)
                            },
                            modifier = Modifier.fillMaxWidth(),
                        ) { Text(if (res.hasUpdate) "前往下载新安装包" else "打开 GitHub 查看") }
                    }
                }
            }
        }
    }
}
