# aosp-system/ — 形态二：硬核 AOSP 定制系统与底层学习

本目录承载 SeleniteOS 的底层操作系统形态，面向 **KVM / Cuttlefish 模拟器、TrebleDroid GSI（DSU 无损测试）**，以及后续的 **一加（OnePlus） / Google Pixel** 参考机型。

| 子目录 | 职责 |
| :--- | :--- |
| `driver-native/` | `OsDriver` 的 AOSP 原生实现，通过 Binder 对接 `SystemServer` 级能力 |
| `system-services/` | 原生 `AiManagerService` 系统服务、本机 MCP 网关与 OS 级红/黄/绿策略强制执行 |
| `patches/` | 针对 `WindowManagerService` / `DisplayManagerService` / `SystemUI` 等模块的源码补丁（含绿区后台 `VirtualDisplay` 工作区） |
| `build-scripts/` | Phase 2 外科手术式 GSI 解包/注入/封包脚本，以及 Phase 3 AOSP / 模拟器启动脚本 |
| `learning-notes/` | Android 启动流程（`init` → `Zygote` → `SystemServer`）、Binder、动态分区、SELinux 与图形合成学习笔记 |

> 本机全量编译 AOSP 前请先阅读 [docs/04-roadmap-and-environment.md](../docs/04-roadmap-and-environment.md) 中的 `ext4` 存储与内存避坑说明。
