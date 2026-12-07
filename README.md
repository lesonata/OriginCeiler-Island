# OriginCeiler 原子岛（独立版）

> 基于 [lesonata/OriginCeiler-zh](https://github.com/lesonata/OriginCeiler-zh) **v1.4.8-zh** 单独提取并增强的 **OriginOS 原子岛专属模块**。

**当前版本 1.0.0**（基于 `OriginCeiler-zh v1.4.8-zh`） · OriginOS 5 / 6 · `arm64-v8a` · LSPosed 1.9.3+ · 需要 Root

本模块去除了液态玻璃、桌面修改、锁屏时钟、系统更新等其他所有系统挂钩与约 180 MB 冗余资源，仅专注于 **OriginOS 原子岛增强**，包体轻量、低开销、零桌面干扰，并使用独立包名 `dev.unvoid.originceiler.island`，安装后直接在桌面显示独立图标，也可与原版 `OriginCeiler-zh` 并存。

---

## 核心特性

### 保留原版主页与设置页，模块仅专注原子岛 7 项功能
1. **实时通知**：启用 vivo 原生原子岛 Live Updates 实时通知管线
2. **全部进度通知**：将下载、传输等常规进度通知自动转换为 vivo SuperX 原子岛胶囊
3. **手电筒控制**：手电筒开启后自动上岛，展开原子岛可无级调节手电筒亮度与光束宽度
4. **通话上岛**：在原子岛展示当前来电/通话卡片，保留接听、挂断等操作按钮与通话计时
5. **验证码上岛**：自动识别通知中的一次性验证码并在原子岛大字展示，支持一键复制并自动收起
6. **消息上岛**：聊天与消息通知滑入原子岛停留数秒，点击即可直达对应会话
7. **隐藏系统横幅**：消息已上岛时自动拦截重复的系统悬浮横幅（可随时开关恢复原生横幅）

### 新增：消息上岛背景色与字体颜色自由定制
- **双态同步生效**：同时作用于**收起态消息胶囊**（胶囊底色、文字颜色与消息气泡图标着色）与**展开态消息卡片**，且严格识别消息标记，绝不误染音乐、计时器、通话、验证码或手电筒胶囊；视图复用时自动无损还原系统原色。
- **实时双态预览**：设置页内置收起胶囊 + 展开卡片双态实时预览。
- **自适应 + 预设 + 自定义调色**：
  - 默认「自适应」（自动采样融合背景并按亮度智能切换深浅文字）；
  - 内置 12 款精选背景色卡与 12 款字体色卡；
  - 支持 `#RRGGBB` / `#AARRGGBB` 十六进制输入，以及色相、饱和度、明度、不透明度（20%–100%）滑块微调，即时生效无需重启 SystemUI。

---

## 项目信息

| 项目 | 说明 |
| --- | --- |
| 应用名称 | OriginCeiler 原子岛 |
| 包名 | `dev.unvoid.originceiler.island` |
| 当前版本 | `1.0.0`（versionCode 100） |
| 基线版本 | `lesonata/OriginCeiler-zh` v1.4.8-zh |
| 模块类型 | LSPosed 模块（Xposed API 93） |
| 桌面显示 | 标准 `MAIN` + `LAUNCHER` 入口，安装后直接在桌面显示应用图标 |
| 适用环境 | vivo / iQOO · OriginOS 5 / 6（Android 15 / 16） · `arm64-v8a` |

---

## 安装与配置步骤

1. 下载最新 Release 中的 `OriginCeiler-Island-v1.0.0.apk` 并安装（安装后桌面会出现 **OriginCeiler 原子岛** 图标）。
2. 打开 **OriginCeiler 原子岛**，授予 **Root 权限**。
3. 打开 **LSPosed** → 模块 → 启用 **OriginCeiler 原子岛**，确认勾选以下两个作用域（仅需这两个）：
   - `com.android.systemui`（系统界面）
   - `com.vivo.systemuiplugin`（系统界面插件）
4. **软重启**（或重启手机）后，进入应用的「模块 → 原子岛」按需开启功能并定制消息上岛配色。

---

## 从源码构建

```bash
git clone https://github.com/lesonata/OriginCeiler-Island.git
cd OriginCeiler-Island
echo "sdk.dir=/path/to/Android/Sdk" > local.properties
./gradlew testDebugUnitTest assembleRelease
```

构建产物位于：`app/build/outputs/apk/release/app-release.apk`

---

## 致谢与声明

- [lesonata/OriginCeiler-zh](https://github.com/lesonata/OriginCeiler-zh)：简体中文基线源码（v1.4.8-zh）
- [unvoiddd/OriginCeiler](https://github.com/unvoiddd/OriginCeiler)：上游项目

**免责声明**：本模块通过 Xposed 挂钩系统界面进程，建议配合 LSPosed 安全模式或防砖模块使用。若遇异常，亦可通过 `adb shell su -c "setprop persist.originceiler.island.safe 1"` 一键停用所有挂钩。
