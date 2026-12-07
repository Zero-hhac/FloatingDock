# 悬浮 Dock（FloatingDock 中文重构版）

一个可高度自定义的 Android 悬浮 Dock：在任何界面上一键打开常用应用，或执行返回、主页、最近任务、音量、媒体控制等系统操作。

本仓库 fork 自 [joshepw/FloatingDock](https://github.com/joshepw/FloatingDock)，在原作基础上做了全面汉化、安全加固和代码重构。感谢原作者。

<div align="center">
  <img src="docs/screenshot_1.png" alt="截图 1" width="30%">
  <img src="docs/screenshot_2.png" alt="截图 2" width="30%">
  <img src="docs/screenshot_3.png" alt="截图 3" width="30%">
</div>

## 📥 下载

到本仓库的 [Releases](https://github.com/Zero-hhac/FloatingDock/releases/latest) 页面下载最新 APK。

> 应用内的“检查更新”只会读取本仓库 Releases 的版本信息，并在浏览器里打开 Releases 页面，**不会**在应用内下载或安装 APK。

## ✨ 功能

- **悬浮 Dock**：在任何界面显示，点击图标直接打开应用
- **系统动作**：返回、主页、最近任务、音量加/减、播放/暂停、上一首/下一首、接听/挂断电话、语音助手、隐藏 Dock
- **可拖动**：开启后长按 Dock 即可拖到任意位置，**松手后位置会被保存**，重启后仍在原处
- **Dock 行为**
  - 动作隐藏：通过“隐藏 Dock”动作把 Dock 收到屏幕边缘，点一下露出的边缘即可恢复
  - 超时隐藏：一段时间（1–60 秒）无操作后自动收起
- **开机启动应用**：开机后自动打开指定应用（例如车机导航）
- **全面自定义**：图标大小、8 个初始位置、背景颜色/透明度、图标颜色/透明度、圆角、图标间距、内边距、X/Y 边距（支持负值）
- **4000+ Material Symbols 图标**，也可使用应用原生图标
- **多 Activity 选择**：适合车机启动器等有多个入口的应用
- **实时生效**：修改设置立即应用到 Dock，无需重启服务
- **屏幕旋转自适应**：旋转或分辨率变化后自动重新定位，不会跑出屏幕
- **多语言**：简体中文（默认）、English、Español

## 🆕 本版本（1.1.0）的主要改动

- 新增**无障碍服务**，“返回 / 最近任务 / 主页”真正可用（旧版依赖普通应用拿不到的 INJECT_EVENTS 权限，返回和最近任务在普通手机上一直无效）
- 主界面新增“权限与设置”区：一眼看清哪些权限已开启，一键跳转设置，并附小米/HyperOS 保活指引
- 删除 6 个不需要或普通应用无法获得的权限，新增 Android 13+ 必需的通知权限
- 开机广播接收器只接收系统广播，不再被任意应用的更新触发
- 检查更新改为只打开 Releases 页面，去掉应用内下载 APK
- 修复：配置变化后原生应用图标被染成纯色、拖动位置不保存、旋转后位置错乱、后台线程弹 Toast 导致的崩溃等
- 代码重构：原来 2000 多行的 BackgroundService 和 1100 多行的 MainActivity 拆成多个职责单一的类
- 全部注释、日志汉化；依赖库升级

详见 [CHANGELOG.md](CHANGELOG.md)。

## 🔐 权限说明

| 权限 | 用途 | 是否必需 |
| --- | --- | --- |
| 悬浮窗（SYSTEM_ALERT_WINDOW） | 在其他应用上方显示 Dock | 必需 |
| 无障碍服务 | 执行“返回 / 主页 / 最近任务”。服务配置为**不读取屏幕内容**，不收集任何数据 | 用这三个动作时必需 |
| 通知（POST_NOTIFICATIONS） | 显示前台服务常驻通知，保证 Dock 不被系统回收 | 强烈建议 |
| 前台服务（FOREGROUND_SERVICE / _SPECIAL_USE） | 让 Dock 常驻；Android 14+ 要求声明服务类型 | 自动授予 |
| 开机自启（RECEIVE_BOOT_COMPLETED） | 开机后自动显示 Dock | 自动授予 |
| 查询已安装应用（QUERY_ALL_PACKAGES） | 列出手机上的应用供你添加到 Dock | 自动授予 |
| 接听电话（ANSWER_PHONE_CALLS） | 仅用于“接听 / 挂断”动作，Dock 里放了这两个动作才需要授权 | 可选 |
| 网络（INTERNET） | 仅用于检查更新 | 自动授予 |

已删除的权限：READ_PHONE_STATE、MODIFY_PHONE_STATE、GET_TASKS、PACKAGE_USAGE_STATS、REQUEST_INSTALL_PACKAGES、WRITE_EXTERNAL_STORAGE。

## 🚀 安装

1. 从 [Releases](https://github.com/Zero-hhac/FloatingDock/releases/latest) 下载 APK 并安装（需要允许“安装未知来源应用”）。
2. 打开应用，在顶部“权限与设置”区依次完成：
   1. **授予悬浮窗权限**
   2. **开启无障碍服务**：设置 → 无障碍 → 已下载的应用（或“更多已下载的服务”）→ 悬浮 Dock → 开启
   3. **允许通知**
   4. 如果 Dock 里放了接听/挂断动作，再**授予通话权限**

> ⚠️ 如果手机上装过签名不同的旧版本（例如原作者发布的 APK，或 release 版和 debug 版混装），系统会提示“签名不一致”无法覆盖安装，需要先卸载旧版，原有的 Dock 配置会丢失。

## 📱 小米 / HyperOS 设置（重要）

HyperOS 对后台应用管得很严，不设置的话 Dock 可能过一会儿就消失，或开机不自启。点主界面的“小米/HyperOS 后台保活设置”按钮会打开本应用的应用详情页，然后：

1. **自启动**：打开
2. **省电策略**：选“无限制”
3. **通知管理**：允许通知
4. **其他权限 / 悬浮窗**：确认“显示悬浮窗”已允许（有的版本还需要允许“后台弹出界面”）
5. **最近任务里锁定**：打开最近任务，长按（或下拉）“悬浮 Dock”卡片 → 锁定，防止一键清理时被关掉
6. HyperOS 有时会在系统更新或长时间未使用后**自动关闭无障碍服务**，如果返回/最近任务突然失灵，回到应用看一下权限状态

## 📖 使用

### 添加应用或动作
1. 点“添加应用”
2. 选择一个应用或系统动作；有多个入口的应用会让你选择 Activity
3. 选择图标（Material 图标或应用原生图标），完成

### 管理 Dock
- **排序**：在列表里按住拖动
- **编辑**：点编辑按钮换图标或换 Activity
- **删除**：点删除按钮
- **开机启动**：点列表项上的开机启动按钮，选一个应用在开机时自动打开

### 拖动 Dock
1. 打开“可拖动”开关
2. 长按 Dock 空白处约 0.5 秒（或长按图标约 1 秒）进入拖动
3. 拖到想要的位置后松手，位置会自动保存
4. 修改“初始位置”或边距，或关闭“可拖动”，会清除保存的拖动位置并回到初始位置

## 🛠️ 从源码构建

需要 JDK 17、Android SDK（platform 36、build-tools 36）。

```bash
git clone https://github.com/Zero-hhac/FloatingDock.git
cd FloatingDock
echo "sdk.dir=/你的/android-sdk路径" > local.properties
./gradlew assembleDebug
# 生成的 APK：app/build/outputs/apk/debug/app-debug.apk
```

## 🧱 代码结构

| 类 | 职责 |
| --- | --- |
| `BackgroundService` | 前台服务生命周期、通知、监听配置广播 |
| `DockWindowController` | 悬浮窗创建、图标、定位、拖动、隐藏/显示动画 |
| `DockPositionCalculator` | 屏幕尺寸、8 个预设位置、边缘隐藏位置的计算 |
| `DockTouchListener` | 点击 / 长按 / 拖动手势识别 |
| `DockBackground` / `DockIconFactory` | Dock 背景与图标 |
| `ActionExecutor` | 执行系统动作 |
| `DockAccessibilityService` | 通过无障碍执行全局返回/主页/最近任务 |
| `MainActivity` / `SettingsBinder` / `PermissionHelper` | 主界面、设置项绑定、权限引导 |
| `FloatingButtonConfig` / `DockAppManager` | 配置与 Dock 列表的存储（键名与旧版兼容） |
| `UpdateChecker` | 检查本仓库 Releases |
| `BootReceiver` / `ServiceStarter` | 开机自启 |

## 📄 许可与致谢

原项目：[joshepw/FloatingDock](https://github.com/joshepw/FloatingDock)，许可以原仓库说明为准。如果想支持原作者，请查看原仓库 README 中的捐赠方式。

**Developed with ❤️ for the Android community**
