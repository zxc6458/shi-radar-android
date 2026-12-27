# 石山雷达 Android App（Via 风格极简浏览器二合一）

基于 **Kotlin + Android System WebView** 构建（复用手机系统 WebView，不打包臃肿 Chromium，压缩后 APK 约 3~6MB）。

## 功能特点

- **底部 3 个 Tab**：
  - **`📡 石山池`**：离线本地信息流（无服务器也能单独使用！），按平台筛选、展示 `@` 率 / 味冲等级（`核废料` / `重度史` / `够味`）与 `@` 热评预览，点击直接在内置浏览器打开。
  - **`🌐 浏览器`**：类似 Via 的极简浏览器，带 **抖音 / B站 / 贴吧 / 小黑盒** 快捷入口、地址栏、前进/后退/刷新、**手机/电脑 UA 一键切换**。
  - **`⚙️ 设置`**：设置自动入库最低 `@` 率、可选填入**共享后端地址**（例如你电脑上的 `http://192.168.x.x:8788`）和进站口令，挖到的精品自动同步给好友。
- **内置挖矿悬浮窗 (`assets/shi_injector.js`)**：通过 `@JavascriptInterface` 原生桥接 `window.ShiNative`，零插件、零跨域拦截，支持 `监听: 开/关`、`自动刷`、`强投当前页`。

## 打包生成 APK 的两种方式

当前电脑未安装 JDK / Android SDK，提供两种零折腾出包方式：

### 方式 1：GitHub Actions 云端自动出包（最省事，不用装环境）
1. 在 GitHub 新建一个仓库（私有也可以），把本目录（`shi-radar-android/`）推送到 `main` 分支。
2. 进入仓库 **Actions** 页面，等待 `Build ShiRadar Android APK` 跑完（约 2~3 分钟）。
3. 下载 **`ShiRadar-debug-apk`** 压缩包，解压出 `app-debug.apk` 直接发给好友手机安装。

### 方式 2：本机 Android Studio 编译
1. 安装 **Android Studio**（自带 JDK 17 与 Android SDK）。
2. 打开目录 `C:\Users\zxc\.gemini\antigravity\scratch\shi-radar-android`。
3. 菜单栏点 **Build → Build App Bundle(s) / APK(s) → Build APK(s)**，生成的 APK 位于 `app/build/outputs/apk/debug/app-debug.apk`。
