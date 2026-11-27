# 余额通知 (Balance Notifier)

一个最小体积的 Android 应用：根据你填写的 API 查询地址，把接口返回的余额数值常驻显示在状态栏通知里。

## 特性

- 体积极小：Release APK 仅约 40 KB
- 零第三方依赖：纯 Android 框架 + Kotlin，`HttpURLConnection` 拉数据、`org.json` 解析
- 支持 API Key 鉴权：自动按 `Authorization: Bearer <你的Key>` 发送
- 支持嵌套 JSON 路径取值（如 `balance_infos.0.total_balance`），也支持纯文本/数字
- 常驻通知：余额显示在状态栏，点击通知回到应用
- 自动保存查询地址、API Key 和字段路径
- 手动刷新：每次点「刷新余额」按钮触发一次查询

## 使用

1. 安装 APK 后打开应用
2. 在「API 余额查询地址」填入接口地址（需以 `http://` 或 `https://` 开头）
3. 在「API Key」填入密钥（不需要鉴权可留空）
4. 在「余额字段路径」填入余额在返回 JSON 里的位置：用 `.` 连接每层字段，遇到数组用下标数字（从 0 开始）。例如接口返回：

   ```json
   { "balance_infos": [ { "currency": "CNY", "total_balance": "2.25" } ] }
   ```

   要显示 `2.25`，填 `balance_infos.0.total_balance`（DeepSeek 默认已填好）

5. 点「刷新余额」，余额数值会显示在屏幕和状态栏常驻通知中

> 接口返回纯数字/文本（非 JSON）时，「余额字段路径」留空即可直接显示原文。
> 注意：Android 13+ 首次启动需允许「通知」权限；接口建议使用 HTTPS（明文 HTTP 会被系统拦截）。

## 构建

需要 JDK 17+ 和 Android SDK（`compileSdk 34`）。

```bash
./gradlew assembleRelease
```

产物位于 `app/build/outputs/apk/release/app-release.apk`。

用 Android Studio 打开项目根目录即可直接构建、修改。

> Release 默认使用仓库内的测试密钥 `keystore/balance.jks`（密码 `balance123`）签名。
> 正式发布请替换为你自己的证书，并妥善保管密钥，不要把私钥提交到公开仓库。

## 技术要点

- `minSdk 23` / `targetSdk 34`
- 无 androidx / 无 Material / 无网络库，直接使用系统 `HttpURLConnection` + `org.json`
- Release 开启 R8 混淆与资源裁剪以减小体积

## 目录结构

```
BalanceNotifier/
├── app/
│   ├── build.gradle.kts
│   └── src/main/
│       ├── AndroidManifest.xml
│       ├── java/com/example/balancenotifier/MainActivity.kt
│       └── res/
│           ├── layout/activity_main.xml
│           ├── values/strings.xml
│           └── drawable/ic_notification.xml
├── keystore/balance.jks      # 测试签名密钥
├── build.gradle.kts
├── settings.gradle.kts
└── gradle.properties
```

## 开源协议

AMIT License (AI-generated MIT License)

SPDX-License-Identifier: AMIT

Copyright (c) 2026 Klacstun
