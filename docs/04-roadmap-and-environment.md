# 04 · 路线图与本机环境规划

## 1. 当前开发机硬件画像与关键避坑

基于当前 Linux 工作站实测配置：

| 维度 | 实测情况 | 对开发的意义 |
| :--- | :--- | :--- |
| **CPU / 虚拟化** | 16 线程，已装 `qemu-system-x86_64` 与 `docker` | 开启 KVM 后跑安卓 x86_64 模拟器性能接近原生 |
| **内存 / 交换空间** | 23 GiB RAM + 8 GiB zram swap | 跑模拟器与开发 `shell-android/` 绰绰有余；**但全量编译 AOSP 明显偏紧** |
| **系统盘 `/`** | `ext4`，剩余约 **166 GiB** | 足以容纳 Android SDK、Gradle 缓存、KVM 模拟器与 GSI 打包工作区 |
| **数据盘 `/mnt/ssd3000`** | `ntfs`，总容量约 **954 GiB** | **不可直接用于存放或编译 AOSP 源码** |
| **当前缺失工具** | 尚未安装 JDK、Android SDK（`adb` / `fastboot` / `emulator`）、`repo`、`gh` | Phase 1 启动时按需轻量安装 |

### 关键避坑指南
1. **不要第一天就拉取完整 AOSP 源码**
   - 完整 AOSP 14/15/16 源码 + 编译产物通常需要 **380–450 GB 的大小写敏感 Linux 文件系统（`ext4`）** 以及 **48 GB+ 的总内存/Swap**。
   - `/mnt/ssd3000` 为 `ntfs` 格式，不满足 AOSP 编译对 POSIX 权限与符号链接/大小写敏感的强依赖；如果直接往 `/` 拉源码，会立刻塞满 166 GiB 剩余空间。
2. **Phase 3 的正确磁盘方案**
   - 真正进入 AOSP 源码编译前，先在 `/mnt/ssd3000` 上创建一个独立分区或挂载一块 `450 GB+` 的 `ext4` 虚拟磁盘镜像（loop mount），并配置 `32 GB+` 的专用 Swap 文件（或考虑升级物理内存到 32–64 GB）。

---

## 2. 分阶段路线图

### Phase 0 · 仓库与架构基线（当前已完成）
- [x] 敲定项目名称 **SeleniteOS（月光水晶系统）** 与 Apache-2.0 协议。
- [x] 建立 GitHub 仓库 `AllenZhanga/selenite-os`。
- [x] 完成愿景定位、双轨架构、红/黄/绿三区安全规范与路线图文档。
- [x] 初始化 `core/`、`shell-android/`、`aosp-system/` 双轨目录骨架。

---

### Phase 1 · 形态一 MVP（免刷机 AI 系统外壳 + KVM 纯净模拟器）— 已完成 v0.1.0
- **实测环境**：用户空间已安装 Temurin JDK 17（`/home/allen/Android/jdk-17`）、Gradle 8.11.1、Android SDK 35 + Build-Tools 34/35 + `emulator` + 纯净 Android 15 x86_64 AVD（`selenite_avd`）。
- **核心目标**：
  - [x] 搭建 Gradle 多模块工程（`core/` 4 个纯 Kotlin JVM 模块 + `shell-android/` 4 个模块，`rootless` Build Flavor）。
  - [x] 落地 **安全基石**：`core/safety-zones/` 默认规则、锁定红区保护、Fail-Safe 判定、OTP/银行零摄入直通（`RED_BYPASS`）与本地审计日志。
  - [x] 落地 **创意闭环**：**通知炼金术 + 晶体结界**、**光棱剪切池（Prism Drop）**、**阅后即焚晶体微应用（`selenite.microapp.v1` Compose 原生渲染器）**。
  - [x] 落地 **BYOM 闭环**：DeepSeek / DeepSeek-R1 / OpenAI 兼容 / 本地 Ollama 预设 + `AndroidKeyStore` AES-256-GCM 加密存储 + 实时连接测试（已通过 `deepseek-chat` 406ms 实测及 4 区块 JSON 实时结晶）。
  - [x] 落地 **双真机适配**：完整桌面模式（推荐一加）+ 伴侣胶囊模式（推荐小米，含 `SeleniteNowWidgetProvider` 与边缘悬浮光棱）。
  - [x] 自动化验收：15/15 单元测试通过、Android Lint `0 errors`、KVM Android 15 模拟器冷启动零崩溃并通过深浅双色截图视觉验收。
  - [x] 导出可直接侧载真机的 `SeleniteShell-v0.1.0-rootless-debug.apk`。

---

### Phase 2 · 外科手术式 GSI 打包与无损真机验证
- **预计空间占用**：`20–40 GB`（无需拉取和全量编译 AOSP）。
- **核心目标**：
  1. 基于开源预编译的 **TrebleDroid 纯净 AOSP GSI** `system.img` 底包，编写可复现的解包 → 定制 → 封包脚本（`aosp-system/build-scripts/`）。
  2. 精简多余组件，将 `SeleniteShell` 注入 `/system/priv-app/SeleniteShell/`，补齐 `privapp-permissions` 白名单、SELinux 策略与开机动画。
  3. 使用 Android 原生 **DSU（Dynamic System Updates）** 在已解锁 Bootloader 的 Treble 设备上实现**不覆盖原厂系统、不清空数据的双系统无损试启动**。
  4. 在此阶段沉淀首批底层笔记（`aosp-system/learning-notes/`）：动态分区、`init` → `Zygote` → `SystemServer` 启动树、特权应用权限模型。

---

### Phase 3 · 形态二满血版（AOSP 源码定制与内核底层深挖）
- **前置条件**：在 `/mnt/ssd3000` 准备 `ext4` 构建卷 + 扩容 Swap/内存。
- **核心目标**：
  1. 同步 AOSP + TrebleDroid 补丁集 + GKI 通用内核源码，跑通模拟器（Cuttlefish / QEMU）完整编译与启动。
  2. 在 `SystemServer` 中用 Binder 实现原生 `AiManagerService`（托管本机 MCP 网关、OS 级红/黄/绿策略强制执行）。
  3. 切换 `shell-android/` 构建变体链接 `aosp-system/driver-native/`，彻底替代原生 `Launcher3`。
  4. 在 **绿区范围** 内原型验证 `WindowManagerService` / `DisplayManagerService` 后台 `VirtualDisplay` 并发 AI 工作区。
  5. 定制统一晶体视觉的 `SystemUI` 与原生 `QuickStep` 手势，并在 **一加（OnePlus）或 Google Pixel** 参考机型上实机验证。
