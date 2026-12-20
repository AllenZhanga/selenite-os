# core/ — 共享核心层

本目录存放 SeleniteOS 两种形态 **100% 共享** 的核心逻辑，优先采用纯 Kotlin / JVM 友好模块设计，不直接绑定某一种底层系统权限实现。

| 子模块 | 职责 |
| :--- | :--- |
| `ai-brain/` | BYOM 模型路由（DeepSeek / Claude / Gemini / OpenAI 兼容 / 本地 Ollama）、意图路由器与 MCP 客户端 |
| `safety-zones/` | 红 / 黄 / 绿三区分类器、Policy Guard、敏感通知过滤与人工确认门 |
| `local-memory/` | 本地加密偏好与上下文库、可复用技能卡片（Skill Cards）与动作审计日志 |
| `os-driver-api/` | 统一的 `OsDriver` 接口与 `DriverCapabilities` 能力发现契约 |

详见 [docs/02-architecture.md](../docs/02-architecture.md) 与 [docs/03-safety-zones.md](../docs/03-safety-zones.md)。
