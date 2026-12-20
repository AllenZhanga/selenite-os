package os.selenite.core.safety

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import os.selenite.core.driver.IncomingNotification

class SafetyZonesTest {

    @Test
    fun `locked red apps cannot be downgraded`() {
        val classifier = ZoneClassifier()
        assertEquals(SafetyZone.RED, classifier.classify("cmb.pb", "招商银行").zone)
        assertTrue(classifier.classify("cmb.pb", "招商银行").locked)

        val result = classifier.setUserOverride("cmb.pb", SafetyZone.GREEN)
        assertTrue(result.isFailure)
        assertEquals(SafetyZone.RED, classifier.classify("cmb.pb").zone)
    }

    @Test
    fun `unknown packages fail safe to yellow`() {
        val classifier = ZoneClassifier()
        val rule = classifier.classify("com.random.unknownapp", "未知小众应用")
        assertEquals(SafetyZone.YELLOW, rule.zone)
        assertFalse(rule.locked)
    }

    @Test
    fun `user can adjust non-locked apps`() {
        val classifier = ZoneClassifier()
        val result = classifier.setUserOverride("com.tencent.mm", SafetyZone.RED)
        assertTrue(result.isSuccess)
        assertEquals(SafetyZone.RED, classifier.classify("com.tencent.mm").zone)
    }

    @Test
    fun `policy guard denies red context read and prism shard collection`() {
        val sink = InMemoryAuditSink()
        val guard = PolicyGuard(ZoneClassifier(), sink)

        val readDecision = guard.evaluate(PolicyAction.ReadContext("com.eg.android.AlipayGphone", "支付宝"))
        assertTrue(readDecision is PolicyDecision.DenyRedZone)

        val shardDecision = guard.evaluate(PolicyAction.CollectShard("cmb.pb", "招商银行", "余额"))
        assertTrue(shardDecision is PolicyDecision.DenyRedZone)

        val confirmDecision = guard.evaluate(
            PolicyAction.YellowIrreversibleAction("com.tencent.mm", "微信", "发送消息", "晚上见"),
        )
        assertTrue(confirmDecision is PolicyDecision.RequireConfirmation)

        val logs = sink.snapshot()
        assertEquals(3, logs.size)
        assertEquals(AuditStatus.CONFIRM, logs[0].status)
        assertEquals(AuditStatus.BLOCKED, logs[1].status)
        assertEquals(AuditStatus.BLOCKED, logs[2].status)
    }

    @Test
    fun `notification alchemy zero-ingests OTP and red-zone content`() {
        val sink = InMemoryAuditSink()
        val engine = NotificationAlchemyEngine(ZoneClassifier(), sink)

        val otpNotice = IncomingNotification(
            id = "n1",
            packageName = "com.android.mms",
            appLabel = "短信",
            title = "【招商银行】",
            text = "您的验证码为 849201，5分钟内有效",
            timestampMillis = 1000L,
        )
        val (outcome, next) = engine.process(otpNotice, NotificationAlchemySnapshot())
        assertTrue(outcome is AlchemyOutcome.RedBypass)
        assertEquals(1, next.redBypassCount)
        val auditDetail = sink.snapshot().first().detail
        assertFalse("OTP digits must NEVER appear in audit log", auditDetail.contains("849201"))
    }

    @Test
    fun `notification alchemy extracts pickup code, passes urgent, and absorbs promo noise`() {
        val sink = InMemoryAuditSink()
        val engine = NotificationAlchemyEngine(ZoneClassifier(), sink)
        var snap = NotificationAlchemySnapshot()

        val pickupNotice = IncomingNotification(
            id = "p1",
            packageName = "com.cainiao.wireless",
            appLabel = "菜鸟",
            title = "包裹已到菜鸟驿站",
            text = "您的顺丰包裹取件码 4-2-8819，请凭码领取",
            timestampMillis = 2000L,
        )
        val (pOutcome, s1) = engine.process(pickupNotice, snap)
        snap = s1
        assertTrue(pOutcome is AlchemyOutcome.PickupCodeExtracted)
        assertEquals("4-2-8819", snap.pickupCodes.first().code)
        assertEquals("顺丰", snap.pickupCodes.first().courier)

        val urgentNotice = IncomingNotification(
            id = "u1",
            packageName = "com.sankuai.meituan",
            appLabel = "美团",
            title = "外卖已送达",
            text = "骑手已放在外卖柜 3 号格",
            timestampMillis = 3000L,
        )
        val (uOutcome, s2) = engine.process(urgentNotice, snap)
        snap = s2
        assertTrue(uOutcome is AlchemyOutcome.UrgentPassThrough)
        assertEquals(1, snap.urgentItems.size)

        val promoNotice = IncomingNotification(
            id = "pr1",
            packageName = "com.taobao.taobao",
            appLabel = "淘宝",
            title = "双12限时大促",
            text = "满减优惠券领券立减50元，秒杀开始",
            timestampMillis = 4000L,
        )
        val (prOutcome, s3) = engine.process(promoNotice, snap)
        snap = s3
        assertTrue(prOutcome is AlchemyOutcome.AbsorbedNoise)
        assertEquals(1, snap.promoCount)
        assertEquals(1, snap.totalAbsorbedNoise)
    }
}
