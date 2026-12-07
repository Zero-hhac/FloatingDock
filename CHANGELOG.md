# 更新日志

本文件记录悬浮 Dock 的所有重要变更。

格式参考 [Keep a Changelog](https://keepachangelog.com/zh-CN/1.0.0/)，版本号遵循 [语义化版本](https://semver.org/lang/zh-CN/)。
1.0.2 及更早的条目为原作者 joshepw 的记录，保留原文。

## [1.1.0] - 2026-12-07

### 新增
- 无障碍服务 `DockAccessibilityService`：通过 `performGlobalAction` 实现返回、主页、最近任务（配置为不读取窗口内容）
- 主界面“权限与设置”区：显示悬浮窗、无障碍、通知、通话权限状态，一键跳转；小米/HyperOS 自启动与省电设置指引
- Android 13+ 通知权限 `POST_NOTIFICATIONS`
- 拖动后的位置会被保存（新增键 `drag_position_x` / `drag_position_y`，旧键全部保留）
- 屏幕旋转 / 尺寸变化后自动重新定位
- 简体中文成为默认语言（`values/`），英文移至 `values-en/`，保留西班牙文

### 修复
- 返回、最近任务在普通手机上无效（旧实现依赖签名级 INJECT_EVENTS 权限，且在主线程调用 `Instrumentation`）
- 音量、媒体键改用 `AudioManager`，不再发送可被任意应用接收的 `MEDIA_BUTTON` 广播
- 接听电话不再依赖 READ_PHONE_STATE，未授权时给出提示
- 配置变化后原生应用图标被染成纯色
- 可拖动与非可拖动模式下“居中”位置计算不一致；位置计算逻辑重复 4 份
- 隐藏 / 显示动画未取消导致的抖动；x、y 两个动画各自刷新窗口
- 检查更新：非 200 响应和无 APK 时在后台线程回调导致崩溃；Activity 关闭后仍弹窗；`v1.0.2-beta` 类版本号解析失败
- Dock 列表 JSON 损坏时应用崩溃
- 修改“可拖动”或保存设置时不再停止再重启服务

### 安全
- 开机接收器不再监听任意应用的 `PACKAGE_REPLACED`、`QUICKBOOT_POWERON`（可被其他应用伪造）、`LOCKED_BOOT_COMPLETED`（解锁前读取加密存储会崩溃），去掉 priority 和 directBootAware
- 服务内部广播在所有 Android 版本上都以不导出方式注册
- 检查更新改为指向 Zero-hhac/FloatingDock，并且只在浏览器中打开经过校验的 Releases 链接，删除应用内 APK 下载（原实现未校验下载地址，文件名取自 tag 存在路径穿越风险）
- 删除权限：MODIFY_PHONE_STATE、GET_TASKS、PACKAGE_USAGE_STATS、READ_PHONE_STATE、REQUEST_INSTALL_PACKAGES、WRITE_EXTERNAL_STORAGE

### 重构
- `BackgroundService`（2034 行）拆分为 `BackgroundService`、`DockWindowController`、`DockPositionCalculator`、`DockTouchListener`、`DockBackground`、`DockIconFactory`、`AppLauncher`、`ServiceStarter`、`DockIntents`
- `MainActivity`（1178 行）拆分为 `MainActivity`、`SettingsBinder`、`PermissionHelper`；改用 Activity Result API 和 `getBindingAdapterPosition`
- 前台服务使用 `ServiceCompat.startForeground` 并声明 `specialUse` 类型及用途说明
- 依赖升级：appcompat 1.7.1、material 1.12.0、activity 1.10.1、constraintlayout 2.2.1、recyclerview 1.4.0、gson 2.13.1（移入版本目录）
- 注释、日志全部汉化；删除未使用的布局 `gesture_slider.xml` 和误提交的 APK、IDE 文件

## [1.0.2] - 2025-11-15

### Added
- **Automatic Update Checker**: New feature to check for app updates directly from GitHub releases
  - Manual update check button in settings
  - Automatic version comparison with latest GitHub release
  - Direct download of APK from GitHub releases
  - Option to open GitHub releases page in browser
- **Drag and Drop Reordering**: Dock apps can now be reordered by dragging items in the list
  - Visual drag handle indicator on each dock app item
  - Long-press to drag and reorder apps
  - Changes are automatically saved and reflected in the dock

### Changed
- **UI Layout Improvements**: 
  - "Check for updates" button moved to bottom section with other action buttons
  - Improved button organization and layout consistency

### Technical Improvements
- **Update Checker Implementation**: 
  - GitHub API integration for release checking
  - Semantic version comparison
  - DownloadManager integration for APK downloads
  - Proper permission handling for Android 8.0+ installations

## [1.0.1] - 2025-11-15

### Added
- **Auto-start App**: Configure a specific app to launch automatically when the service starts (only on first service start, not on restart)
- **Draggable Dock**: Toggle to enable/disable dock dragging. When enabled, long-press (1 second) on the dock or icons to drag it to a new position
- **Dock Behavior Options**:
  - **Hide on action**: Dock can be hidden using the "Hide Dock" system action
  - **Hide after time**: Dock automatically hides after a configurable timeout (1-60 seconds). Timer resets when icons are clicked or when dragging
- **Hide Dock System Action**: New system action to manually hide the dock
- **Hide Timeout Configuration**: Configurable timeout for auto-hide behavior (in seconds)
- **Visual Drag Indicator**: White rounded bar indicator appears when the dock is hidden, showing the exposed area
- **Negative Margins Support**: Dock can now be positioned off-screen using negative margin values (-200 to 200 dp)
- **Real-time Configuration Updates**: Configuration changes are now applied instantly without service restart, with smooth animations
- **Multi-language Support**: Added English and Spanish language support
- **Dynamic Material Symbols Loading**: Material Symbols icons are now loaded from JSON file at runtime, supporting all 4,000+ icons

### Changed
- **Separate Horizontal/Vertical Margins**: Margins are now configured separately for X and Y axes
- **Automatic Save on Dock Changes**: Adding, editing, or deleting dock apps now automatically saves and updates the service
- **Improved Position Calculation**: Better positioning logic for draggable and non-draggable modes
- **Service Restart on Draggable Toggle**: Service now restarts when draggable mode is toggled to ensure proper initialization
- **Removed "Fixed" Behavior**: "Fixed" behavior option removed (functionality merged with "Hide on action")

### Fixed
- **Position Inversion Bug**: Fixed issue where initial position was inverted (top/bottom, left/right)
- **Vertical Margin Not Working**: Fixed vertical margin not being applied correctly
- **Margin Changes on Draggable Toggle**: Fixed margins changing unexpectedly when toggling draggable mode
- **Hidden Dock Position Calculation**: Fixed dock not hiding completely off-screen when hiding to the right
- **Indicator Position**: Fixed drag indicator position calculation when switching between draggable modes
- **Click Functionality with Draggable**: Fixed icon clicks not working when draggable mode was enabled
- **NullPointerException in dockAppsEqual**: Fixed crash when comparing dock apps with null values

### Removed
- **Keyboard Detection**: Removed automatic dock hiding when keyboard opens (feature removed per user request)
- **"Fixed" Behavior Option**: Removed from dock behavior options (merged with "Hide on action")
- **"center_center" Position**: Removed from position options (migrated to "center_left" for existing users)

### Technical Improvements
- **Code Cleanup**: Removed unused methods and variables (`scheduleServiceRestart`, `settingsUpdateHandler`, `settingsUpdateRunnable`)
- **Deprecated Code Removal**: Removed deprecated `getLegacyIconNames()` method from `MaterialIconHelper`
- **BroadcastReceiver Implementation**: Added real-time configuration updates via BroadcastReceiver instead of service restarts
- **Improved Animation System**: Enhanced animations for dock hiding/showing with border radius transitions
- **Better State Management**: Improved handling of dock hidden/visible states during configuration changes

## [1.0.0] - 2025-11-14

### Initial Release

- **Floating Dock**: Access favorite applications from any screen
- **System Actions**: Control functions like Home, Back, Volume, Media playback, and more
- **Full Customization**:
  - Configurable icon size
  - Initial dock position (9 positions available)
  - Background color and transparency
  - Icon color and transparency
  - Dock border radius
  - Icon spacing
  - Icon padding
  - Margins from edges
- **Material Symbols Icons**: Over 4,000 icons available
- **Native Icons**: Option to use each application's native icon
- **Activity Selection**: For apps with multiple activities (like car launchers)
- **Auto Start**: The service starts automatically on system boot
- **Keyboard Detection**: The dock automatically hides when the keyboard opens

