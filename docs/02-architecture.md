# 02 · 系统架构设计

## 1. 总体分层架构

SeleniteOS 采用严格解耦的**三层架构**，通过 `OsDriver` 能力接口将“上层交互与 AI 大脑”同“底层操作系统权限实现”彻底隔离：

```text
┌──────────────────────────────────────────────────────────────────────┐
│  呈现与交互层（UI Shell）                                             │
│  极简 AI 桌面 · 动态意图卡片流 · 灵动识屏胶囊 · 技能卡片 · 审计日志页  │
└──────────────────────────────────┬───────────────────────────────────┘
                                   │
┌──────────────────────────────────▼───────────────────────────────────┐
│  core/ — 共享核心层（100% 跨形态复用）                                │
│  ┌──────────────┐ ┌──────────────┐ ┌──────────────┐ ┌─────────────┐  │
│  │  ai-brain/   │ │safety-zones/ │ │local-memory/ │ │os-driver-api│  │
│  │ BYOM 模型路由 │ │ 红/黄/绿策略  │ │ 加密个人记忆  │ │ 统一驱动契约 │  │
│  │ MCP & 意图编排│ │ 通知与权限守卫│ │ 技能卡片存储  │ │ 与能力发现   │  │
│  └──────────────┘ └──────────────┘ └──────────────┘ └──────┬──────┘  │
└────────────────────────────────────────────────────────────┼─────────┘
                                                             │ OsDriver
                    ┌────────────────────────────────────────┴─────────┐
                    ▼                                                  ▼
┌────────────────────────────────────┐   ┌────────────────────────────────────┐
│ shell-android/driver-rootless/     │   │ aosp-system/driver-native/         │
│ （形态一：免刷机 APK 实现）           │   │ （形态二：AOSP 系统原生实现）         │
│ · Intent / DeepLink / Web 快车道    │   │ · Binder 对接 AiManagerService     │
│ · NotificationListener 聚合与过滤   │   │ · 绿区 VirtualDisplay 并发工作区    │
│ · 可选 Shizuku (无线调试 UID 2000)  │   │ · 原生 SystemUI / QuickStep 集成    │
│ · 可选黄区透明辅助通道               │   │ · 平台密钥签名 /system/priv-app     │
└────────────────────────────────────┘   └────────────────────────────────────┘
```

**关键架构收益**：
- 上层业务只依赖 `core/os-driver-api/`，完全不关心自己当前是作为普通 APK 运行，还是以 `/system/priv-app` 身份编进了 AOSP 镜像。
- 开发期在 KVM 纯净 AOSP 模拟器中以 APK 形态秒级热更新，稳定后通过构建变体（Build Flavor）切换至 `driver-native` 即可直接编译进系统镜像。

---

## 2. 共享核心层（`core/`）

所有模块优先采用纯 Kotlin / JVM 友好设计，便于单元测试与跨模块复用：

### 2.1 `core/ai-brain/`
- **BYOM Provider 抽象**：统一封装对话、流式输出、函数调用（Tool Calling）与多模态视觉输入，支持 DeepSeek、Claude、Gemini、任意 OpenAI 兼容接口，以及局域网 Ollama / 未来端侧小模型（SLM）。
- **意图路由器（Intent Router）**：根据用户指令与当前上下文，优先匹配“技能卡片 / 本地工具 / Intent 快车道 / 官方 MCP 接口”，仅在确实需要时才进入多步推理或黄区人工辅助流程。
- **MCP 客户端**：连接本地及用户授权的外部 Model Context Protocol 工具服务，统一暴露标准化工具清单。

### 2.2 `core/safety-zones/`
- **三区分类器（Zone Classifier）**：依据包名、应用分类、当前 Activity 页面特征与用户自定义规则，判定目标属于 **Green / Yellow / Red** 哪一区。
- **策略守卫（Policy Guard）**：在每一次屏幕读取、Intent 派发、通知摄入、输入执行前进行拦截校验；红区操作直接硬拒绝并记录审计事件。
- **通知过滤器**：在通知文本到达 LLM 之前，丢弃红区包名通知及敏感模式（如银行扣款、验证码 OTP 等）。
- **人工确认门（Confirmation Gate）**：对黄区不可逆动作（发送消息、提交订单、登录、修改账号设置等）强制生成可视化确认卡片，未经用户明确点击/生物认证不得继续。

### 2.3 `core/local-memory/`
- **加密偏好与上下文库**：本机加密存储常用地址、习惯偏好、近期任务摘要（可一键清空或导出）。
- **技能卡片（Skill Cards）**：将多步高频指令固化为桌面一张可点击/可编辑的微应用卡片（如“下班回家”“会议纪要整理”“今日通勤概览”）。
- **动作审计日志（Action Audit Log）**：完整记录 AI 何时读取了何种上下文、调用了哪个工具或跳转了哪个 App，确保全程透明可溯源。

### 2.4 `core/os-driver-api/`
定义统一的 `OsDriver` 接口与 `DriverCapabilities` 能力发现结构：

```kotlin
data class DriverCapabilities(
    val supportsBackgroundWorkspace: Boolean, // 形态二绿区 VirtualDisplay
    val supportsSystemUiControl: Boolean,     // 形态二状态栏/控制中心/锁屏接管
    val supportsNativeGestures: Boolean,      // 形态二 QuickStep 原生手势
    val supportsDeepLinkRouting: Boolean,     // Intent / DeepLink 快车道
    val supportsNotificationStream: Boolean,  // 通知聚合流
    val supportsOptionalShizuku: Boolean,     // 形态一可选无线调试能力
)
```

- 上层 UI 与 `ai-brain` 根据运行时返回的 `DriverCapabilities` 自动优雅降级（形态一）或解锁满血特性（形态二）。
- 核心驱动能力域划分为：
  1. **App 检索与 Intent 调度**（启动应用、DeepLink 直达、分享/查询系统能力）
  2. **通知流接管**（经 `safety-zones` 过滤后聚合为动态意图卡片）
  3. **上下文感知**（按分区策略决定是否允许读取当前绿区/黄区内容）
  4. **工作区管理**（形态一为前台路由；形态二提供绿区后台 `VirtualDisplay`）
  5. **系统状态与快捷开关**（音量、亮度、勿扰、定时提醒等合法 API / 系统服务接口）

---

## 3. 形态一设计：`shell-android/`（免刷机 APK）

### 3.1 技术选型：Kotlin + Jetpack Compose
- **常驻内存低、响应极快**：桌面每天被唤醒几十上百次，原生渲染比跨平台框架（Flutter / RN / Web）更省内存、手势更跟手。
- **零摩擦对齐系统接口**：直接调用 Android Role、NotificationListener、Binder、Shizuku 与平台 API。
- **面向未来 AOSP 演进**：现代 AOSP `SystemUI` 与原生组件也在持续引入 Kotlin + Jetpack Compose，未来迁入 `aosp-system/` 几乎零重写成本。

### 3.2 四大用户可见模块（Phase 1 已落地）
1. **极简 AI 活桌面（`launcher-ui/`，`ROLE_HOME`）**
   - **通知炼金术 + 晶体结界**：`NotificationAlchemyEngine` 将低优噪音静默折叠为一句摘要，紧急事件（外卖/打车/@我）穿透提醒，红区/OTP 验证码通知严格执行 **零读取零摄入直通（`RED_BYPASS`）**，并自动提取快递取件码置顶。
   - **阅后即焚晶体微应用（`selenite.microapp.v1`）**：AI 或本地引擎输出声明式 JSON，由 `CrystalMicroAppCard` 使用 Jetpack Compose 原生渲染（支持汇率换算、清单、AA 分账、番茄钟、打卡进度条、预算条、摘要键值与快捷 Intent），用完一键「结晶归档」并支持撤销恢复。
   - **底部常驻 Selenite 指令栏**：优先匹配红区拦截、黄区人工确认门、微应用造物、官方 Intent 快车道，最后走 BYOM 模型回复。
   - **极速应用抽屉**：中文 + 拼音首字母秒搜，实时标注红/黄/绿分区与锁定状态。
2. **光棱剪切池（`overlay-capsule/`，Prism Drop）**
   - 通过标准 `ACTION_SEND` / `PROCESS_TEXT`（`PrismDropShareActivity`）、剪贴板与可选边缘悬浮光棱（`PrismEdgeOverlayService`）零打字收集跨应用碎片；进入红区应用时自动拒绝采集并记入审计日志。
   - 一键通过 DeepSeek / OpenAI 兼容接口（或离线本地合成器）折射结晶成原生微应用并钉回活桌面。
3. **双通道执行引擎（`driver-rootless/`）**
   - **快车道（默认，零高危权限）**：标准 `Intent`、`DeepLink`、`AlarmClock`、`CalendarContract`、网页检索与 `AndroidKeyStore` AES-256-GCM 硬件加密存储。
   - **慢车道（Phase 2 可选）**：预留 `OsDriver` 能力扩展位，未来按需接入 Shizuku 与黄区透明辅助通道。
4. **双运行模式与桌面小组件**
   - **完整桌面模式（推荐一加 / Pixel / AOSP）** 与 **伴侣胶囊模式（推荐小米澎湃 OS）**，伴侣模式搭配 `SeleniteNowWidgetProvider` 原生桌面小组件与侧边光棱胶囊，完整保留原厂全面屏手势。

### 3.3 权限天花板对照表

| 能力 | 第一档：标准 APK（默认） | 第二档：可选 Shizuku<br>（无线调试 UID 2000） | 第三档：AOSP 源码版（形态二） |
| :--- | :--- | :--- | :--- |
| 替换主桌面与极速应用抽屉 | ✅ `ROLE_HOME` | ✅ | ✅ 系统唯一桌面 |
| 全局 AI 助理入口与卡片聚合 | ✅ `ROLE_ASSISTANT` + 通知监听 | ✅ | ✅ 系统级集成 |
| BYOM 大脑、本地记忆与 Intent 快车道 | ✅ 完全够用 | ✅ | ✅ |
| 冻结可停用的预装软件（Debloat） | ❌ | ✅ | ✅ 编译阶段直接剔除 |
| 接管锁屏、状态栏与下拉控制中心 | ❌ 系统签名封死 | ❌ | ✅ 重写/定制 `SystemUI` |
| 原生丝滑全面屏手势与多任务动画 | ⚠️ 部分国产 ROM 强禁 | ❌ | ✅ `priv-app` + `QuickStep` |
| 绿区后台隐形 `VirtualDisplay` 并发工作区 | ❌ | ❌ | ✅ `WindowManager` 原生支持 |
| 永不被杀的系统级服务保活 | ⚠️ 需用户关省电限制 | ⚠️ | ✅ 驻留 `SystemServer` |
| 彻底根除原厂广告与底层遥测后台 | ❌ | ⚠️ 仅局部冻结 | ✅ 源码构建极致纯净 |

---

## 4. 形态二设计：`aosp-system/`（AOSP 定制系统）

1. **原位升级为系统特权应用**
   - 同一套 `shell-android/` 工程通过 Build Flavor 链接 `aosp-system/driver-native/`，使用平台密钥签名并预置到 `/system/priv-app/SeleniteShell/`，附带对应的 `privapp-permissions` 白名单，替代原生 `Launcher3`。
2. **原生系统服务：`AiManagerService`**
   - 在 `SystemServer` 中注册 Binder 系统服务，统一托管本机 MCP 网关、红/黄/绿策略强制执行（OS-level enforcement）与加密本地记忆访问权限，避免普通 App 常驻后台的开销与被杀问题。
3. **绿区后台并发工作区（`VirtualDisplay`）**
   - 面向**绿区应用**（如浏览器网页检索、笔记、日历、开源工具、支持官方协议的应用），借助 `DisplayManagerService` / `WindowManagerService` 提供离屏虚拟工作区，让 AI 在后台并发整理多份资料、写入日程，用户在前台照常浏览或沟通，完成后仅以极简卡片通知结果。
   - **安全铁律**：严禁将红区应用（银行、支付、政务、竞技游戏）放入虚拟工作区，也不做任何伪装物理触控或对抗安全校验的修改。
4. **纯净系统裁剪与定制 `SystemUI`**
   - 移除不必要的预装组件与广告/遥测服务；逐步引入统一晶体质感视觉的锁屏、通知胶囊与控制中心，并补齐本土易用特性（中文排版优化、长截屏、精细后台省电策略等）。
