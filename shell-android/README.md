# shell-android/ — 形态一：免刷机极简 AI 系统外壳

本目录是 SeleniteOS 优先落地的轻量化产品形态，基于 **Kotlin + Jetpack Compose** 构建，交付物为可直接安装在任意安卓手机（含锁死 Bootloader 国产机型）与纯净 AOSP 模拟器的 `SeleniteShell.apk`。

支持两种运行模式：
- **完整桌面模式（Full Launcher Mode）**：接管 `ROLE_HOME`，适合不限制第三方桌面手势的设备与模拟器。
- **伴侣胶囊模式（Companion Capsule Mode）**：保留原厂桌面与手势，仅启用侧边灵动 AI 胶囊、桌面小组件与意图引擎。

| 子模块 | 职责 |
| :--- | :--- |
| `launcher-ui/` | 极简 AI 桌面（Now 动态意图卡片流、底部 AI 指令栏、极速应用抽屉）与设置/审计页 |
| `overlay-capsule/` | 全局悬浮灵动识屏胶囊（`ROLE_ASSISTANT`）与通知监听聚合（`NotificationListenerService`） |
| `driver-rootless/` | `OsDriver` 的免刷机实现（Intent / DeepLink / Web 快车道 + 可选 Shizuku 与黄区透明辅助通道） |

未来演进至形态二时，同一套 UI 通过 Build Flavor 切换链接 `aosp-system/driver-native/` 即可编入 `/system/priv-app/SeleniteShell/`。
