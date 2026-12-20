# SeleniteOS（月光水晶系统）

> An open, local-first AI-native mobile OS architecture — one codebase running as a rootless Android shell and scaling to custom AOSP, with strict Red/Yellow/Green safety zones.

开源、本地优先的 AI 原生手机系统架构：**一套代码，两种形态**。既可以免刷机作为全安卓通用的极简 AI 系统桌面运行，也可以平滑演进为深度定制的纯净 AOSP 操作系统，并内置严格的 **红 / 黄 / 绿三区安全隔离**。

---

## 命名寓意

**Selenite（月光水晶 / 透石膏水晶）**源自月亮女神 Selene，呈洁白通透的层状丝绸晶体结构。它呼应 SeleniteOS 的三个核心设计原则：

- **纯净通透**：零广告、零遥测、本地优先（Local-First），用户完全掌控个人数据与所选模型。
- **天然分层**：上层交互外壳与底层系统驱动清晰解耦，安全策略按红 / 黄 / 绿严格分层。
- **光感极简**：以“动态意图卡片 + 随时呼出的灵动胶囊”替代拥挤的图标网格与红点噪音。

---

## 核心理念：一套代码，两种形态

```text
┌────────────────────────────────────────────────────────────────┐
│  core/ — 共享灵魂（100% 同一套核心代码）                           │
│  BYOM 大脑 · 红/黄/绿三区安全引擎 · 本地加密记忆与技能卡片          │
└───────────────────────────────┬────────────────────────────────┘
                                │ 统一抽象接口 (OsDriver)
            ┌───────────────────┴───────────────────┐
            ▼                                       ▼
┌───────────────────────┐             ┌──────────────────────────┐
│ shell-android/ (形态一)│             │  aosp-system/ (形态二)    │
│ 轻量化免刷机 APK        │             │  定制 AOSP 满血系统       │
│ · ROLE_HOME 极简桌面   │             │ · /system/priv-app 特权  │
│ · 灵动识屏胶囊 & 卡片   │             │ · 原生 AiManagerService  │
│ · 伴侣胶囊模式 (兼容限制│             │ · 绿区后台 VirtualDisplay │
│   第三方桌面手势的机型) │             │ · 定制 SystemUI & 零广告  │
│ → 任何安卓手机立即可装  │             │ → KVM 模拟器 / 一加 / Pixel│
└───────────────────────┘             └──────────────────────────┘
```

- **形态一（`shell-android/`）**：优先落地的轻量化实用路线。无需解锁 Bootloader 或刷机，保留原厂相机算法、微信/支付宝指纹支付与系统保修，任何安卓手机安装 APK 即可体验。
- **形态二（`aosp-system/`）**：面向极客体验与底层原理深挖的满血系统路线。从纯净 AOSP 裁剪编译，彻底清除预装广告与臃肿后台，并解锁普通 APK 无法获得的系统特权。

> 手机里原有的微信、支付宝、美团、银行、游戏等 App **100% 照常保留与使用**。SeleniteOS 改变的是“人与 App 的交互调度方式”，而不是替代你的现有应用生态。

---

## 红 / 黄 / 绿三区安全隔离

| 分区 | 定位 | 典型范围 | AI 权限边界 |
| :--- | :--- | :--- | :--- |
| **绿区（Green）** | 自主并发安全区 | 浏览器网页检索、日历、笔记、邮件、本地文件、系统工具、开源应用，以及支持官方 `Intent` / `AppFunctions` / `MCP` 的应用 | 允许 AI 自主执行；在 AOSP 形态二中可使用后台 `VirtualDisplay` 并发工作区 |
| **黄区（Yellow）** | 前台透明辅助区 | 外卖、打车、电商、社交等主流第三方封闭应用 | 仅限前台可见、低频透明辅助（识屏提取、直达页面）；发送/下单/登录/改设置等不可逆操作**必须人工确认** |
| **红区（Red）** | 系统硬隔离禁区 | 银行、支付/收银台、政务/税务、实名核验、密码管理器、竞技手游 | 强制主屏人工操作；**严禁** AI 截屏、读 UI 树、注入输入、或采集/存储相关通知与上下文 |

---

## 仓库结构

```text
selenite-os/
├── README.md
├── LICENSE                                  # Apache-2.0（与 AOSP 开源协议一致）
├── docs/                                    # 规划、架构、安全规范与路线图文档
│   ├── 01-vision-and-positioning.md         # 愿景、国内现实诊断、竞品差异化与双轨策略
│   ├── 02-architecture.md                   # 双轨同源架构、OsDriver 接口与模块设计
│   ├── 03-safety-zones.md                   # 红 / 黄 / 绿三区安全隔离与风控边界规范
│   └── 04-roadmap-and-environment.md        # 开发机硬件画像、避坑说明与三阶段路线图
├── core/                                    # 【共享核心】ai-brain / safety-zones / local-memory / os-driver-api
├── shell-android/                           # 【形态一】免刷机极简 AI 系统外壳（Kotlin + Jetpack Compose）
└── aosp-system/                             # 【形态二】AOSP 定制源码、GSI 打包与底层学习笔记
```

---

## 文档导航

1. [愿景与定位（01-vision-and-positioning.md）](docs/01-vision-and-positioning.md) — 为什么今天做不了全民刷机、为什么选择“双轨同源”、我们与 AutoGLM / 豆包 / 原厂 AI 的差异化。
2. [系统架构设计（02-architecture.md）](docs/02-architecture.md) — `core/` 共享模块、`OsDriver` 能力发现抽象、APK 权限天花板与 AOSP 原生特权对照。
3. [红 / 黄 / 绿三区安全隔离规范（03-safety-zones.md）](docs/03-safety-zones.md) — 三层真实风控分析、分区硬性规则、通知过滤与策略审计模型。
4. [路线图与本机环境规划（04-roadmap-and-environment.md）](docs/04-roadmap-and-environment.md) — 硬件约束与存储避坑指南，以及 Phase 0 → Phase 3 的分阶段里程碑。

---

## 开源协议

本项目采用 [Apache License 2.0](LICENSE)，与 Android Open Source Project (AOSP) 保持完全一致。
