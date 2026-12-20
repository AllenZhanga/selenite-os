package os.selenite.core.ai

import os.selenite.core.driver.PrismShard
import os.selenite.core.memory.ChecklistItem
import os.selenite.core.memory.CrystalActionChip
import os.selenite.core.memory.CrystalBlock
import os.selenite.core.memory.CrystalMicroApp
import os.selenite.core.memory.CrystalTemplates
import os.selenite.core.memory.KeyValueEntry
import os.selenite.core.memory.MicroAppSchemaParser
import os.selenite.core.safety.PolicyAction
import os.selenite.core.safety.PolicyGuard
import java.util.UUID

/**
 * Deterministic offline synthesizer so Ephemeral Micro-Apps and Prism Drop
 * work instantaneously even before the user configures an API key,
 * and serve as a graceful fallback if a network call fails.
 */
class LocalCrystalSynthesizer {

    fun fromPrompt(prompt: String, nowMillis: Long = System.currentTimeMillis()): CrystalMicroApp {
        val text = prompt.trim()
        return when {
            text.contains("AA", ignoreCase = true) || text.contains("分账") || text.contains("平摊") -> {
                val total = AMOUNT_REGEX.find(text)?.groupValues?.get(1)?.toDoubleOrNull() ?: 480.0
                val people = PEOPLE_REGEX.find(text)?.groupValues?.get(1)?.toIntOrNull()?.coerceIn(2, 16) ?: 4
                CrystalTemplates.aaBillSplitTemplate(total, people, nowMillis)
            }
            text.contains("番茄") || text.contains("专注") || text.contains("计时") -> {
                val mins = MINUTES_REGEX.find(text)?.groupValues?.get(1)?.toIntOrNull()?.coerceIn(5, 120) ?: 25
                CrystalTemplates.pomodoroTemplate(mins, nowMillis)
            }
            text.contains("喝水") || text.contains("饮水") || text.contains("打卡") -> {
                val goal = CUPS_REGEX.find(text)?.groupValues?.get(1)?.toIntOrNull()?.coerceIn(1, 24) ?: 8
                CrystalTemplates.hydrationTemplate(goal, nowMillis)
            }
            text.contains("东京") || text.contains("日本") || text.contains("旅行") || text.contains("行程") -> {
                CrystalTemplates.tokyoTripTemplate(nowMillis)
            }
            else -> {
                val items = text
                    .replace("帮我", "")
                    .replace(Regex("(做个|生成|建一个|清单|微应用)"), "")
                    .split(Regex("[,，、;；\\n]"))
                    .map { it.trim() }
                    .filter { it.isNotBlank() }
                    .ifEmpty { listOf(text.ifBlank { "待办事项" }) }
                    .take(6)
                    .mapIndexed { idx, label -> ChecklistItem(id = "l-$idx", label = label, done = false) }
                CrystalMicroApp(
                    id = "local-${UUID.randomUUID().toString().take(8)}",
                    title = text.take(18).ifBlank { "临时晶体清单" },
                    origin = "本地引擎结晶 · 阅后即焚",
                    createdAtMillis = nowMillis,
                    blocks = listOf(
                        CrystalBlock.ChecklistBlock(heading = "待办清单", items = items),
                    ),
                )
            }
        }
    }

    fun fromShards(shards: List<PrismShard>, nowMillis: Long = System.currentTimeMillis()): CrystalMicroApp {
        val combined = shards.joinToString("\n") { it.text }
        val blocks = mutableListOf<CrystalBlock>()

        // Detect foreign currency for smart converter block
        when {
            combined.contains("日元") || combined.contains("JPY", ignoreCase = true) || combined.contains("东京") || combined.contains("¥1400") -> {
                blocks += CrystalBlock.CurrencyConverterBlock(fromCurrency = "JPY", toCurrency = "CNY", rate = 0.048, amount = 3800.0)
            }
            combined.contains("美元") || combined.contains("USD", ignoreCase = true) || combined.contains("$") -> {
                blocks += CrystalBlock.CurrencyConverterBlock(fromCurrency = "USD", toCurrency = "CNY", rate = 7.25, amount = 100.0)
            }
        }

        val entries = shards.take(4).map { shard ->
            KeyValueEntry(key = shard.sourceLabel, value = shard.text.take(44))
        }
        if (entries.isNotEmpty()) {
            blocks += CrystalBlock.KeyValueBlock(heading = "光棱提炼", entries = entries)
        }

        val checklistItems = shards.mapIndexed { idx, shard ->
            ChecklistItem(id = "sh-$idx", label = "${shard.sourceLabel}：${shard.text.take(32)}", done = false)
        }
        blocks += CrystalBlock.ChecklistBlock(heading = "行动项", items = checklistItems)

        val actionChips = mutableListOf<CrystalActionChip>()
        val destMatch = DESTINATION_REGEX.find(combined)
        if (destMatch != null) {
            actionChips += CrystalActionChip(label = "导航${destMatch.value}", actionType = "navigate", payload = destMatch.value)
        }
        if (combined.contains("航班") || combined.contains("起飞") || combined.contains("会议") || combined.contains("周")) {
            actionChips += CrystalActionChip(label = "加入日历", actionType = "calendar", payload = shards.firstOrNull()?.text?.take(30) ?: "光棱日程")
        }
        if (actionChips.isNotEmpty()) {
            blocks += CrystalBlock.IntentActionRowBlock(actions = actionChips)
        }

        return CrystalMicroApp(
            id = "prism-${UUID.randomUUID().toString().take(8)}",
            title = if (combined.contains("东京")) "东京光棱行动卡" else "光棱结晶行动卡（${shards.size} 项）",
            origin = "由 ${shards.size} 颗光棱碎片结晶 · 本地",
            createdAtMillis = nowMillis,
            blocks = blocks,
        )
    }

    companion object {
        private val AMOUNT_REGEX = Regex("(\\d+(?:\\.\\d+)?)\\s*(?:元|块|rmb|¥)?", RegexOption.IGNORE_CASE)
        private val PEOPLE_REGEX = Regex("(\\d+)\\s*人")
        private val MINUTES_REGEX = Regex("(\\d+)\\s*分钟")
        private val CUPS_REGEX = Regex("(\\d+)\\s*杯")
        private val DESTINATION_REGEX = Regex("(新宿|羽田|浦东|虹桥|首都机场|涉谷|静安寺|三号会议室)")
    }
}

data class CrystallizeResult(
    val microApp: CrystalMicroApp,
    val usedRemoteLlm: Boolean,
    val note: String,
)

class PrismCrystallizer(
    private val llmClient: LlmClient,
    private val localSynthesizer: LocalCrystalSynthesizer,
    private val policyGuard: PolicyGuard,
) {
    suspend fun crystallizeShards(shards: List<PrismShard>, config: ByomConfig): CrystallizeResult {
        if (shards.isEmpty()) {
            val emptyApp = localSynthesizer.fromPrompt("临时清单")
            return CrystallizeResult(emptyApp, usedRemoteLlm = false, note = "未收集碎片，已创建空白清单")
        }
        val userPayload = shards.mapIndexed { idx, s ->
            "${idx + 1}. [${s.sourceLabel} / ${s.contentLabel}] ${s.text}"
        }.joinToString("\n")

        if (config.isConfigured) {
            val remote = llmClient.complete(
                config = config,
                systemPrompt = MICRO_APP_SYSTEM_PROMPT,
                userPrompt = "把以下跨应用光棱碎片结晶为一张可交互的微应用卡片 JSON：\n$userPayload",
                maxTokens = 900,
                jsonMode = true,
            )
            val parsed = remote.mapCatching { MicroAppSchemaParser.parseAndValidate(it).getOrThrow() }
            if (parsed.isSuccess) {
                val app = parsed.getOrThrow().copy(origin = "由 ${config.displayName} 折射结晶 · ${shards.size} 颗碎片")
                policyGuard.evaluate(PolicyAction.SynthesizeMicroApp(app.title))
                return CrystallizeResult(app, usedRemoteLlm = true, note = "已通过 ${config.model} 实时结晶")
            }
            val fallback = localSynthesizer.fromShards(shards)
            policyGuard.evaluate(PolicyAction.SynthesizeMicroApp("${fallback.title}（本地回退）"))
            return CrystallizeResult(
                fallback,
                usedRemoteLlm = false,
                note = "云端结晶异常，已回退本地引擎：${parsed.exceptionOrNull()?.message?.take(48) ?: "解析失败"}",
            )
        }

        val app = localSynthesizer.fromShards(shards)
        policyGuard.evaluate(PolicyAction.SynthesizeMicroApp(app.title))
        return CrystallizeResult(app, usedRemoteLlm = false, note = "本地引擎零延迟结晶（配置 API Key 可解锁云端智能结晶）")
    }

    suspend fun synthesizeFromPrompt(prompt: String, config: ByomConfig): CrystallizeResult {
        if (config.isConfigured) {
            val remote = llmClient.complete(
                config = config,
                systemPrompt = MICRO_APP_SYSTEM_PROMPT,
                userPrompt = "根据用户需求生成一张声明式原生微应用 JSON：\n$prompt",
                maxTokens = 900,
                jsonMode = true,
            )
            val parsed = remote.mapCatching { MicroAppSchemaParser.parseAndValidate(it).getOrThrow() }
            if (parsed.isSuccess) {
                val app = parsed.getOrThrow().copy(origin = "${config.displayName} 对话造物 · 阅后即焚")
                policyGuard.evaluate(PolicyAction.SynthesizeMicroApp(app.title))
                return CrystallizeResult(app, usedRemoteLlm = true, note = "已通过 ${config.model} 生成")
            }
        }
        val app = localSynthesizer.fromPrompt(prompt)
        policyGuard.evaluate(PolicyAction.SynthesizeMicroApp(app.title))
        return CrystallizeResult(app, usedRemoteLlm = false, note = "已通过本地引擎生成原生微应用")
    }

    companion object {
        const val MICRO_APP_SYSTEM_PROMPT = """
你是 SeleniteOS（月光水晶系统）的声明式微应用引擎。
请只输出一个合法的 JSON 对象，不要输出任何额外说明或 Markdown 代码块，严格符合 schemaVersion "selenite.microapp.v1"。

可用 blocks 类型（每个对象必须包含 "type" 和 "id"）：
1. currency_converter: { "type": "currency_converter", "id": "cur1", "fromCurrency": "JPY", "toCurrency": "CNY", "rate": 0.048, "amount": 3800 }
2. checklist: { "type": "checklist", "id": "chk1", "heading": "清单标题", "items": [{ "id": "i1", "label": "事项", "done": false }] }
3. bill_split: { "type": "bill_split", "id": "aa1", "totalAmount": 480, "peopleCount": 4, "serviceFeeRate": 0.0, "paidFlags": [true,false,false,false] }
4. countdown_timer: { "type": "countdown_timer", "id": "t1", "label": "专注", "durationSeconds": 1500, "remainingSeconds": 1500, "running": false }
5. progress_counter: { "type": "progress_counter", "id": "p1", "label": "进度", "current": 0, "goal": 8, "unit": "杯" }
6. budget_bar: { "type": "budget_bar", "id": "b1", "label": "预算", "spent": 0, "total": 5000, "currencySymbol": "¥" }
7. key_value: { "type": "key_value", "id": "kv1", "heading": "摘要", "entries": [{ "key": "时间", "value": "周三" }] }
8. intent_action_row: { "type": "intent_action_row", "id": "act1", "actions": [{ "id": "a1", "label": "导航", "actionType": "navigate", "payload": "地点" }] }

actionType 仅限: navigate, calendar, alarm, search, copy。
顶级字段必须包含:
{
  "schemaVersion": "selenite.microapp.v1",
  "title": "简短中文标题（<=16字）",
  "origin": "光棱结晶 · 纯本地",
  "ttl": "EPHEMERAL_UNTIL_ARCHIVED",
  "blocks": [ ... 1 到 4 个最匹配的区块 ... ]
}
"""
    }
}
