package os.selenite.core.safety

import kotlinx.serialization.Serializable
import java.util.UUID

@Serializable
data class ConfirmationRequest(
    val id: String,
    val appName: String,
    val packageName: String,
    val actionTitle: String,
    val channelDescription: String,
    val draftPreview: String,
)

sealed interface PolicyAction {
    data class ReadContext(val packageName: String, val appLabel: String = "") : PolicyAction
    data class CollectShard(val packageName: String, val appLabel: String = "", val label: String = "") : PolicyAction
    data class DispatchIntent(val packageName: String, val appLabel: String = "", val summary: String = "") : PolicyAction
    data class YellowIrreversibleAction(
        val packageName: String,
        val appLabel: String,
        val actionTitle: String,
        val draftPreview: String,
    ) : PolicyAction
    data class SynthesizeMicroApp(val title: String) : PolicyAction
}

sealed interface PolicyDecision {
    data object Allow : PolicyDecision
    data class RequireConfirmation(val request: ConfirmationRequest) : PolicyDecision
    data class DenyRedZone(val reason: String) : PolicyDecision
}

class PolicyGuard(
    private val classifier: ZoneClassifier,
    private val auditSink: AuditSink,
    private val clock: () -> Long = { System.currentTimeMillis() },
) {
    fun evaluate(action: PolicyAction): PolicyDecision {
        return when (action) {
            is PolicyAction.ReadContext -> {
                val rule = classifier.classify(action.packageName, action.appLabel)
                if (rule.zone == SafetyZone.RED) {
                    val reason = "红区硬隔离（${action.appLabel.ifBlank { action.packageName }}）：零截屏/零UI树读取"
                    audit(AuditStatus.BLOCKED, SafetyZone.RED, "PolicyGuard", reason)
                    PolicyDecision.DenyRedZone(reason)
                } else {
                    audit(
                        AuditStatus.ALLOWED,
                        rule.zone,
                        "PolicyGuard",
                        "允许读取${zoneZh(rule.zone)}上下文：${action.appLabel.ifBlank { action.packageName }}",
                    )
                    PolicyDecision.Allow
                }
            }

            is PolicyAction.CollectShard -> {
                val rule = classifier.classify(action.packageName, action.appLabel)
                if (rule.zone == SafetyZone.RED) {
                    val reason = "进入红区（${action.appLabel.ifBlank { action.packageName }}）：光棱已自动隐身，禁收任何碎片"
                    audit(AuditStatus.BLOCKED, SafetyZone.RED, "PrismDrop", reason)
                    PolicyDecision.DenyRedZone(reason)
                } else {
                    audit(
                        AuditStatus.SHARD,
                        rule.zone,
                        "PrismDrop",
                        "吸入晶粒：${action.appLabel.ifBlank { action.packageName }}${if (action.label.isNotBlank()) " · ${action.label}" else ""}",
                    )
                    PolicyDecision.Allow
                }
            }

            is PolicyAction.DispatchIntent -> {
                val rule = classifier.classify(action.packageName, action.appLabel)
                if (rule.zone == SafetyZone.RED) {
                    val reason = "红区指令硬拦截：${action.appLabel.ifBlank { action.packageName }} 仅限主屏人工操作"
                    audit(AuditStatus.BLOCKED, SafetyZone.RED, "PolicyGuard", reason)
                    PolicyDecision.DenyRedZone(reason)
                } else {
                    audit(
                        AuditStatus.ALLOWED,
                        rule.zone,
                        "IntentRouter",
                        "快车道派发：${action.summary.ifBlank { action.packageName }}",
                    )
                    PolicyDecision.Allow
                }
            }

            is PolicyAction.YellowIrreversibleAction -> {
                val rule = classifier.classify(action.packageName, action.appLabel)
                if (rule.zone == SafetyZone.RED) {
                    val reason = "红区动作硬拦截：${action.appLabel} 严禁 AI 介入"
                    audit(AuditStatus.BLOCKED, SafetyZone.RED, "PolicyGuard", reason)
                    return PolicyDecision.DenyRedZone(reason)
                }
                val req = ConfirmationRequest(
                    id = UUID.randomUUID().toString(),
                    appName = action.appLabel.ifBlank { action.packageName },
                    packageName = action.packageName,
                    actionTitle = action.actionTitle,
                    channelDescription = "Intent 直达 / 前台人工接管",
                    draftPreview = action.draftPreview,
                )
                audit(
                    AuditStatus.CONFIRM,
                    SafetyZone.YELLOW,
                    "ConfirmationGate",
                    "待人工确认：${req.appName} · ${req.actionTitle}",
                )
                PolicyDecision.RequireConfirmation(req)
            }

            is PolicyAction.SynthesizeMicroApp -> {
                audit(
                    AuditStatus.CRYSTALLIZED,
                    SafetyZone.GREEN,
                    "MicroAppEngine",
                    "生成原生晶体微应用：${action.title}",
                )
                PolicyDecision.Allow
            }
        }
    }

    private fun audit(status: AuditStatus, zone: SafetyZone, source: String, detail: String) {
        auditSink.record(
            AuditEvent(
                id = UUID.randomUUID().toString(),
                timestampMillis = clock(),
                status = status,
                zone = zone,
                source = source,
                detail = detail,
            ),
        )
    }

    companion object {
        fun zoneZh(zone: SafetyZone): String = when (zone) {
            SafetyZone.GREEN -> "绿区"
            SafetyZone.YELLOW -> "黄区"
            SafetyZone.RED -> "红区"
        }
    }
}
