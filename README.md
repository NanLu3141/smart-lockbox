# 智能蓝牙锁盒自律 App（Android 原生版）

本工程基于 **Kotlin + Jetpack Compose + 原生 Android BLE** 构建，已直接对接 `KS-CB` 系列实体蓝牙锁盒 GATT 协议：
- **广播过滤**：名称包含 `KS-CB`（无需系统配对，直连 GATT）
- **主控服务**：`0000FFE0-0000-1000-8000-00805F9B34FB`
- **写入特征值**：`0000FFE3-0000-1000-8000-00805F9B34FB`（`WRITE_TYPE_NO_RESPONSE`）
  - 开启/释放指令：`0x01, 0x06`
  - 复位/闭合指令：`0x01, 0x00`
- **电池服务**：`0000180F-...` / 特征值 `00002A19-...`（`READ` 实时电量 `0~100%`）

## 云端一键编译 APK（无需本机装 Android Studio）
1. 在 GitHub 创建一个新仓库，将本 `android-app` 目录内的全部文件推送到 `main` 分支。
2. 打开仓库顶部的 **Actions** 标签页，等待 `Build Android Debug APK` 运行完成（约 2~3 分钟）。
3. 在运行结果页底部 **Artifacts** 下载 `SmartLockbox-debug-apk`，解压出 `app-debug.apk` 安装到 Android 手机即可实机连接 `KS-CB-Trapped` 测试开锁。
