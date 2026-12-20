package os.selenite.core.memory

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.UUID

const val CRYSTAL_SCHEMA_VERSION = "selenite.microapp.v1"

@Serializable
enum class CrystalTtl {
    EPHEMERAL_UNTIL_ARCHIVED,
    DAILY_RESET,
    PINNED,
}

@Serializable
data class ChecklistItem(
    val id: String = UUID.randomUUID().toString(),
    val label: String,
    val done: Boolean = false,
)

@Serializable
data class KeyValueEntry(
    val key: String,
    val value: String,
)

@Serializable
data class CrystalActionChip(
    val id: String = UUID.randomUUID().toString(),
    val label: String,
    /** One of: navigate, calendar, alarm, search, copy */
    val actionType: String,
    val payload: String,
)

@Serializable
sealed interface CrystalBlock {
    val id: String

    @Serializable
    @SerialName("currency_converter")
    data class CurrencyConverterBlock(
        override val id: String = "cur-${UUID.randomUUID().toString().take(6)}",
        val fromCurrency: String = "JPY",
        val toCurrency: String = "CNY",
        val rate: Double = 0.048,
        val amount: Double = 1000.0,
    ) : CrystalBlock

    @Serializable
    @SerialName("checklist")
    data class ChecklistBlock(
        override val id: String = "chk-${UUID.randomUUID().toString().take(6)}",
        val heading: String = "行动清单",
        val items: List<ChecklistItem> = emptyList(),
    ) : CrystalBlock

    @Serializable
    @SerialName("bill_split")
    data class BillSplitBlock(
        override val id: String = "aa-${UUID.randomUUID().toString().take(6)}",
        val totalAmount: Double = 480.0,
        val peopleCount: Int = 4,
        val serviceFeeRate: Double = 0.0,
        val paidFlags: List<Boolean> = List(4) { it == 0 },
    ) : CrystalBlock {
        fun effectiveTotal(): Double = totalAmount * (1.0 + serviceFeeRate.coerceIn(0.0, 0.5))
        fun perPerson(): Double = effectiveTotal() / peopleCount.coerceAtLeast(1)
    }

    @Serializable
    @SerialName("countdown_timer")
    data class CountdownTimerBlock(
        override val id: String = "tmr-${UUID.randomUUID().toString().take(6)}",
        val label: String = "深潜专注",
        val durationSeconds: Int = 1500,
        val remainingSeconds: Int = 1500,
        val running: Boolean = false,
    ) : CrystalBlock

    @Serializable
    @SerialName("progress_counter")
    data class ProgressCounterBlock(
        override val id: String = "cnt-${UUID.randomUUID().toString().take(6)}",
        val label: String = "今日打卡",
        val current: Int = 0,
        val goal: Int = 8,
        val unit: String = "次",
    ) : CrystalBlock

    @Serializable
    @SerialName("budget_bar")
    data class BudgetBarBlock(
        override val id: String = "bdg-${UUID.randomUUID().toString().take(6)}",
        val label: String = "预算进度",
        val spent: Double = 0.0,
        val total: Double = 1000.0,
        val currencySymbol: String = "¥",
    ) : CrystalBlock

    @Serializable
    @SerialName("key_value")
    data class KeyValueBlock(
        override val id: String = "kv-${UUID.randomUUID().toString().take(6)}",
        val heading: String = "核心摘要",
        val entries: List<KeyValueEntry> = emptyList(),
    ) : CrystalBlock

    @Serializable
    @SerialName("intent_action_row")
    data class IntentActionRowBlock(
        override val id: String = "act-${UUID.randomUUID().toString().take(6)}",
        val actions: List<CrystalActionChip> = emptyList(),
    ) : CrystalBlock
}

@Serializable
data class CrystalMicroApp(
    val id: String = UUID.randomUUID().toString(),
    val schemaVersion: String = CRYSTAL_SCHEMA_VERSION,
    val title: String,
    val origin: String = "晶体微应用 · 纯本地",
    val ttl: CrystalTtl = CrystalTtl.EPHEMERAL_UNTIL_ARCHIVED,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val blocks: List<CrystalBlock>,
)

@Serializable
data class ArchivedCrystal(
    val id: String,
    val title: String,
    val origin: String,
    val summaryMarkdown: String,
    val archivedAtMillis: Long,
    val snapshotJson: String,
)

object MicroAppJsonCodec {
    val json: Json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        prettyPrint = true
        classDiscriminator = "type"
    }

    fun encode(app: CrystalMicroApp): String = json.encodeToString(app)

    fun decode(raw: String): CrystalMicroApp = json.decodeFromString(raw)
}

/**
 * Strictly validates LLM-generated or persisted declarative micro-app JSON.
 * Prevents oversized payloads, unknown schema versions, or invalid numeric bounds.
 */
object MicroAppSchemaParser {
    private val CODE_FENCE_REGEX = Regex("^```(?:json)?\\s*([\\s\\S]*?)\\s*```$", RegexOption.IGNORE_CASE)

    fun parseAndValidate(rawOutput: String): Result<CrystalMicroApp> {
        val cleaned = extractJsonObject(rawOutput.trim())
            ?: return Result.failure(IllegalArgumentException("未找到合法的 JSON 对象"))

        return runCatching {
            val parsed = MicroAppJsonCodec.decode(cleaned)
            require(parsed.schemaVersion == CRYSTAL_SCHEMA_VERSION) {
                "不支持的 schema 版本: ${parsed.schemaVersion}"
            }
            require(parsed.title.isNotBlank()) { "微应用标题不能为空" }
            require(parsed.blocks.isNotEmpty()) { "微应用至少需要一个渲染区块" }

            val sanitizedBlocks = parsed.blocks.take(8).map { sanitizeBlock(it) }
            parsed.copy(
                id = parsed.id.ifBlank { UUID.randomUUID().toString() },
                title = parsed.title.trim().take(36),
                origin = parsed.origin.trim().take(48).ifBlank { "BYOM 结晶 · 纯本地" },
                blocks = sanitizedBlocks,
            )
        }
    }

    fun toArchiveSummary(app: CrystalMicroApp, nowMillis: Long = System.currentTimeMillis()): ArchivedCrystal {
        val lines = mutableListOf("# ${app.title}", "_${app.origin}_")
        app.blocks.forEach { block ->
            when (block) {
                is CrystalBlock.ChecklistBlock -> {
                    val done = block.items.count { it.done }
                    lines += "- ${block.heading}：$done/${block.items.size} 完成"
                    block.items.forEach { item ->
                        lines += "  - [${if (item.done) "x" else " "}] ${item.label}"
                    }
                }
                is CrystalBlock.BillSplitBlock -> {
                    lines += "- AA 分账：总计 ¥${"%.1f".format(block.effectiveTotal())} / ${block.peopleCount} 人（人均 ¥${"%.1f".format(block.perPerson())}）"
                }
                is CrystalBlock.ProgressCounterBlock -> {
                    lines += "- ${block.label}：${block.current}/${block.goal} ${block.unit}"
                }
                is CrystalBlock.BudgetBarBlock -> {
                    lines += "- ${block.label}：${block.currencySymbol}${"%.0f".format(block.spent)} / ${block.currencySymbol}${"%.0f".format(block.total)}"
                }
                is CrystalBlock.KeyValueBlock -> {
                    block.entries.forEach { lines += "- ${it.key}：${it.value}" }
                }
                is CrystalBlock.CurrencyConverterBlock -> {
                    val res = block.amount * block.rate
                    lines += "- 汇率记录：${block.amount} ${block.fromCurrency} ≈ ${"%.1f".format(res)} ${block.toCurrency}"
                }
                is CrystalBlock.CountdownTimerBlock -> {
                    lines += "- 专注计时：${block.label}（${block.durationSeconds / 60} 分钟）"
                }
                is CrystalBlock.IntentActionRowBlock -> Unit
            }
        }
        return ArchivedCrystal(
            id = app.id,
            title = app.title,
            origin = app.origin,
            summaryMarkdown = lines.joinToString("\n"),
            archivedAtMillis = nowMillis,
            snapshotJson = MicroAppJsonCodec.encode(app),
        )
    }

    private fun sanitizeBlock(block: CrystalBlock): CrystalBlock = when (block) {
        is CrystalBlock.CurrencyConverterBlock -> block.copy(
            rate = block.rate.coerceIn(0.0001, 10000.0),
            amount = block.amount.coerceIn(0.0, 100_000_000.0),
        )
        is CrystalBlock.BillSplitBlock -> {
            val count = block.peopleCount.coerceIn(1, 20)
            val padded = (0 until count).map { idx -> block.paidFlags.getOrElse(idx) { false } }
            block.copy(
                totalAmount = block.totalAmount.coerceIn(0.0, 10_000_000.0),
                peopleCount = count,
                serviceFeeRate = block.serviceFeeRate.coerceIn(0.0, 0.5),
                paidFlags = padded,
            )
        }
        is CrystalBlock.CountdownTimerBlock -> {
            val dur = block.durationSeconds.coerceIn(10, 7200)
            block.copy(durationSeconds = dur, remainingSeconds = block.remainingSeconds.coerceIn(0, dur))
        }
        is CrystalBlock.ProgressCounterBlock -> {
            val goal = block.goal.coerceIn(1, 1000)
            block.copy(goal = goal, current = block.current.coerceIn(0, goal))
        }
        is CrystalBlock.BudgetBarBlock -> {
            val total = block.total.coerceAtLeast(1.0)
            block.copy(total = total, spent = block.spent.coerceAtLeast(0.0))
        }
        else -> block
    }

    private fun extractJsonObject(text: String): String? {
        val fenced = CODE_FENCE_REGEX.find(text)
        val candidate = fenced?.groupValues?.get(1)?.trim() ?: text
        val start = candidate.indexOf('{')
        val end = candidate.lastIndexOf('}')
        if (start < 0 || end <= start) return null
        return candidate.substring(start, end + 1)
    }
}
