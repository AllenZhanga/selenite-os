package os.selenite.core.ai

import kotlinx.coroutines.test.runTest
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import os.selenite.core.driver.IntentAction
import os.selenite.core.driver.PrismShard
import os.selenite.core.safety.InMemoryAuditSink
import os.selenite.core.safety.PolicyGuard
import os.selenite.core.safety.ZoneClassifier

class AiBrainTest {

    @Test
    fun `openai compatible client parses completion and reports latency on testConnection`() = runTest {
        val server = MockWebServer()
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setBody("""{"choices":[{"message":{"role":"assistant","content":"OK"}}]}"""),
        )
        server.start()
        try {
            val client = OpenAiCompatibleLlmClient()
            val config = ByomConfig(
                providerId = "deepseek",
                displayName = "DeepSeek",
                baseUrl = server.url("/v1").toString(),
                model = "deepseek-chat",
                apiKey = "sk-test-dummy-not-real",
            )
            val check = client.testConnection(config)
            assertTrue(check.success)
            assertEquals("OK", check.modelReply)
            val recorded = server.takeRequest()
            assertEquals("/v1/chat/completions", recorded.path)
            assertEquals("Bearer sk-test-dummy-not-real", recorded.getHeader("Authorization"))
        } finally {
            server.shutdown()
        }
    }

    @Test
    fun `prism crystallizer uses remote llm when valid json returned and falls back on bad json`() = runTest {
        val server = MockWebServer()
        val validJson = """
            {"choices":[{"message":{"role":"assistant","content":"{\"schemaVersion\":\"selenite.microapp.v1\",\"title\":\"东京精简卡\",\"origin\":\"DeepSeek\",\"blocks\":[{\"type\":\"checklist\",\"id\":\"c1\",\"heading\":\"行前\",\"items\":[{\"id\":\"i1\",\"label\":\"带护照\",\"done\":false}]}]}"}}]}
        """.trimIndent()
        server.enqueue(MockResponse().setResponseCode(200).setBody(validJson))
        server.enqueue(MockResponse().setResponseCode(200).setBody("""{"choices":[{"message":{"role":"assistant","content":"not json at all"}}]}"""))
        server.start()

        try {
            val sink = InMemoryAuditSink()
            val guard = PolicyGuard(ZoneClassifier(), sink)
            val crystallizer = PrismCrystallizer(OpenAiCompatibleLlmClient(), LocalCrystalSynthesizer(), guard)
            val config = ByomConfig("deepseek", "DeepSeek", server.url("/v1").toString(), "deepseek-chat", "sk-dummy")
            val shards = listOf(
                PrismShard("1", "com.xingin.xhs", "小红书", "美食", "新宿柚子盐拉面 ¥1400 日元", 1L),
                PrismShard("2", "com.tencent.mm", "微信", "行程", "周三落地去新宿酒店", 2L),
            )

            val first = crystallizer.crystallizeShards(shards, config)
            assertTrue(first.usedRemoteLlm)
            assertEquals("东京精简卡", first.microApp.title)

            val second = crystallizer.crystallizeShards(shards, config)
            assertFalse(second.usedRemoteLlm)
            assertTrue(second.microApp.blocks.isNotEmpty())
        } finally {
            server.shutdown()
        }
    }

    @Test
    fun `intent router enforces red block, yellow confirm, fast lane, and micro-app spawn`() = runTest {
        val sink = InMemoryAuditSink()
        val guard = PolicyGuard(ZoneClassifier(), sink)
        val crystallizer = PrismCrystallizer(OpenAiCompatibleLlmClient(), LocalCrystalSynthesizer(), guard)
        val router = IntentRouter(guard, crystallizer, OpenAiCompatibleLlmClient())
        val unconfigured = ByomConfig.DEEPSEEK_CHAT

        val red = router.route("打开招商银行查余额", unconfigured)
        assertTrue(red is RouteResult.BlockedRedZone)

        val yellow = router.route("给张三发微信说晚到10分钟", unconfigured)
        assertTrue(yellow is RouteResult.RequireYellowConfirmation)

        val nav = router.route("导航去虹桥火车站", unconfigured)
        assertTrue(nav is RouteResult.FastLaneIntent)
        assertTrue((nav as RouteResult.FastLaneIntent).action is IntentAction.Navigate)

        val spawn = router.route("帮我做个 6 人 600 元 AA 分账", unconfigured)
        assertTrue(spawn is RouteResult.SpawnMicroApp)
        assertEquals("6 人聚餐 AA 分账", (spawn as RouteResult.SpawnMicroApp).microApp.title)
    }
}
