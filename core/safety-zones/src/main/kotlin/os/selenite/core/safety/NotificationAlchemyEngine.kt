package os.selenite.core.safety

import kotlinx.serialization.Serializable
import os.selenite.core.driver.IncomingNotification
import java.util.UUID

@Serializable
enum class NoiseBucket {
    CHAT_FLOOD,
    PROMO,
    NEWS,
    OTHER,
}

@Serializable
data class PickupCodeItem(
    val id: String,
    val courier: String,
    val code: String,
    val station: String,
    val sourceApp: String,
    val timestampMillis: Long,
    val picked: Boolean = false,
)

@Serializable
data class UrgentPassThroughItem(
    val id: String,
    val title: String,
    val summary: String,
    val packageName: String,
    val appLabel: String,
    val timestampMillis: Long,
)

@Serializable
data class NotificationAlchemySnapshot(
    val chatFloodCount: Int = 0,
    val promoCount: Int = 0,
    val newsCount: Int = 0,
    val otherNoiseCount: Int = 0,
    val redBypassCount: Int = 0,
    val latestHighlight: String = "暂无重要动态，噪音已由晶体结界静默吸收",
    val urgentItems: List<UrgentPassThroughItem> = emptyList(),
    val pickupCodes: List<PickupCodeItem> = emptyList(),
) {
    val totalAbsorbedNoise: Int
        get() = chatFloodCount + promoCount + newsCount + otherNoiseCount
}

sealed interface AlchemyOutcome {
    /**
     * Sensitive financial / OTP / Red-zone notification.
     * Deliberately carries NO title or body text to guarantee zero ingestion.
     */
    data class RedBypass(val packageName: String, val appLabel: String) : AlchemyOutcome
    data class UrgentPassThrough(val item: UrgentPassThroughItem) : AlchemyOutcome
    data class PickupCodeExtracted(val item: PickupCodeItem) : AlchemyOutcome
    data class AbsorbedNoise(val bucket: NoiseBucket, val packageName: String, val appLabel: String) : AlchemyOutcome
}

/**
 * Notification Alchemy Engine (通知炼金术):
 * - Red Bypass: Red-zone apps & OTP/bank regex notifications are NEVER read into AI memory/logs.
 * - Urgent Pass-Through: Food delivery arrival, ride arrival, @me, meeting changes pass right through.
 * - Pickup Code Extraction: Cleanly surfaces courier codes on Home.
 * - Absorbed Noise: Quietly folds repetitive promos/chat flood/news into a 1-line digest.
 */
class NotificationAlchemyEngine(
    private val classifier: ZoneClassifier,
    private val auditSink: AuditSink,
    private val clock: () -> Long = { System.currentTimeMillis() },
) {
    fun process(
        notification: IncomingNotification,
        current: NotificationAlchemySnapshot,
        focusMode: Boolean = false,
    ): Pair<AlchemyOutcome, NotificationAlchemySnapshot> {
        val rule = classifier.classify(notification.packageName, notification.appLabel)
        val combined = "${notification.title}\n${notification.text}"

        // 1. Strict Red-zone / OTP zero-ingestion bypass
        if (rule.zone == SafetyZone.RED || isSensitiveFinancialOrOtp(combined)) {
            audit(
                AuditStatus.RED_BYPASS,
                SafetyZone.RED,
                "NotificationAlchemy",
                "红区直通（${notification.appLabel.ifBlank { notification.packageName }}）：敏感/金融/验证码通知零读取零摄入",
            )
            val outcome = AlchemyOutcome.RedBypass(notification.packageName, notification.appLabel)
            val next = current.copy(redBypassCount = current.redBypassCount + 1)
            return outcome to next
        }

        // 2. Pickup code extraction
        val pickup = tryExtractPickupCode(notification)
        if (pickup != null) {
            audit(
                AuditStatus.ALLOWED,
                SafetyZone.GREEN,
                "NotificationAlchemy",
                "提取快递取件码：${pickup.courier} ${pickup.code}（已置顶活桌面）",
            )
            val updatedCodes = listOf(pickup) + current.pickupCodes.filterNot { it.code == pickup.code }
            val next = current.copy(
                pickupCodes = updatedCodes.take(8),
                latestHighlight = "新快递待取：${pickup.courier} ${pickup.code}",
            )
            return AlchemyOutcome.PickupCodeExtracted(pickup) to next
        }

        // 3. Urgent pass-through
        if (isUrgent(combined, notification.category)) {
            val item = UrgentPassThroughItem(
                id = UUID.randomUUID().toString(),
                title = notification.title.ifBlank { notification.appLabel },
                summary = notification.text.take(80),
                packageName = notification.packageName,
                appLabel = notification.appLabel,
                timestampMillis = notification.timestampMillis,
            )
            audit(
                AuditStatus.PASSTHROUGH,
                SafetyZone.YELLOW,
                "NotificationAlchemy",
                "紧急穿透：${item.title}（${notification.appLabel}）",
            )
            val next = current.copy(
                urgentItems = (listOf(item) + current.urgentItems).take(5),
                latestHighlight = "${item.title}：${item.summary.take(28)}",
            )
            return AlchemyOutcome.UrgentPassThrough(item) to next
        }

        // 4. Absorb noise silently
        val bucket = classifyNoiseBucket(combined, notification.packageName, focusMode)
        val next = when (bucket) {
            NoiseBucket.CHAT_FLOOD -> current.copy(chatFloodCount = current.chatFloodCount + 1)
            NoiseBucket.PROMO -> current.copy(promoCount = current.promoCount + 1)
            NoiseBucket.NEWS -> current.copy(newsCount = current.newsCount + 1)
            NoiseBucket.OTHER -> current.copy(otherNoiseCount = current.otherNoiseCount + 1)
        }
        val bucketZh = when (bucket) {
            NoiseBucket.CHAT_FLOOD -> "群聊刷屏"
            NoiseBucket.PROMO -> "电商促销"
            NoiseBucket.NEWS -> "资讯推送"
            NoiseBucket.OTHER -> "低优通知"
        }
        audit(
            AuditStatus.ABSORBED,
            rule.zone,
            "NotificationAlchemy",
            "静默吸收（$bucketZh）：${notification.appLabel.ifBlank { notification.packageName }}",
        )
        return AlchemyOutcome.AbsorbedNoise(bucket, notification.packageName, notification.appLabel) to next
    }

    private fun isSensitiveFinancialOrOtp(text: String): Boolean = SENSITIVE_OTP_BANK_REGEX.containsMatchIn(text)

    private fun isUrgent(text: String, category: String?): Boolean {
        if (category == "call" || category == "alarm" || category == "transport") return true
        return URGENT_REGEX.containsMatchIn(text)
    }

    private fun tryExtractPickupCode(notification: IncomingNotification): PickupCodeItem? {
        val text = "${notification.title} ${notification.text}"
        if (!PICKUP_CONTEXT_REGEX.containsMatchIn(text)) return null
        val match = PICKUP_CODE_REGEX.find(text) ?: return null
        val code = match.groupValues[1]
        val courier = when {
            text.contains("顺丰") -> "顺丰"
            text.contains("京东") -> "京东"
            text.contains("圆通") -> "圆通"
            text.contains("中通") -> "中通"
            text.contains("韵达") -> "韵达"
            text.contains("极兔") -> "极兔"
            else -> "包裹"
        }
        val station = when {
            text.contains("菜鸟") -> "菜鸟驿站"
            text.contains("丰巢") -> "丰巢柜"
            text.contains("妈妈驿站") -> "妈妈驿站"
            else -> "驿站/快递柜"
        }
        return PickupCodeItem(
            id = UUID.randomUUID().toString(),
            courier = courier,
            code = code,
            station = station,
            sourceApp = notification.appLabel,
            timestampMillis = notification.timestampMillis,
        )
    }

    private fun classifyNoiseBucket(text: String, pkg: String, focusMode: Boolean): NoiseBucket {
        val p = pkg.lowercase()
        return when {
            PROMO_REGEX.containsMatchIn(text) || p.contains("taobao") || p.contains("jingdong") || p.contains("pinduoduo") ->
                NoiseBucket.PROMO
            p.contains("tencent.mm") || p.contains("mobileqq") || text.contains("条新消息") || text.contains("群") ->
                NoiseBucket.CHAT_FLOOD
            NEWS_REGEX.containsMatchIn(text) || p.contains("news") || p.contains("toutiao") || p.contains("weibo") || p.contains("zhihu") ->
                NoiseBucket.NEWS
            focusMode -> NoiseBucket.OTHER
            else -> NoiseBucket.OTHER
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
        private val SENSITIVE_OTP_BANK_REGEX = Regex(
            "(验证码|动态码|校验码|安全码|动账|扣款|尾号\\d{4}|转账|支付密码|OTP|verification code|one-time password)",
            RegexOption.IGNORE_CASE,
        )
        private val URGENT_REGEX = Regex(
            "(外卖已送达|骑手已|外卖柜|司机已到达|网约车已到达|车辆已到达|@我|评审改到|会议改期|紧急)",
        )
        private val PICKUP_CONTEXT_REGEX = Regex("(取件码|取货码|凭码|菜鸟驿站|丰巢)")
        private val PICKUP_CODE_REGEX = Regex("([0-9A-Za-z]{1,3}-[0-9]{1,2}-[0-9]{3,5})")
        private val PROMO_REGEX = Regex("(限时|满减|秒杀|优惠券|大促|特惠|折起|红包|补贴|领券|免单)")
        private val NEWS_REGEX = Regex("(早报|晚报|热搜|快讯|头条|推荐阅读|专栏|刚刚发布)")
    }
}
