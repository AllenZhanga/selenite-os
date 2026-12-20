package os.selenite.core.ai

import os.selenite.core.driver.IntentAction
import os.selenite.core.memory.CrystalMicroApp
import os.selenite.core.safety.ConfirmationRequest
import os.selenite.core.safety.PolicyAction
import os.selenite.core.safety.PolicyDecision
import os.selenite.core.safety.PolicyGuard

sealed interface RouteResult {
    data class BlockedRedZone(val reason: String) : RouteResult
    data class RequireYellowConfirmation(val request: ConfirmationRequest) : RouteResult
    data class FastLaneIntent(val action: IntentAction, val summary: String) : RouteResult
    data class SpawnMicroApp(val microApp: CrystalMicroApp, val note: String, val usedRemoteLlm: Boolean) : RouteResult
    data class AssistantReply(val text: String, val usedRemoteLlm: Boolean) : RouteResult
}

/**
 * Intent Router prioritizing:
 * 1. Red-zone hard isolation
 * 2. Yellow-zone human confirmation gate for irreversible actions
 * 3. Ephemeral Crystal Micro-App generation
 * 4. Official Intent / DeepLink fast lanes
 * 5. Concise BYOM assistant reply
 */
class IntentRouter(
    private val policyGuard: PolicyGuard,
    private val crystallizer: PrismCrystallizer,
    private val llmClient: LlmClient,
) {
    suspend fun route(rawCommand: String, config: ByomConfig): RouteResult {
        val cmd = rawCommand.trim()
        if (cmd.isEmpty()) {
            return RouteResult.AssistantReply("输入一句话，或点击上方微应用快捷芯片。", usedRemoteLlm = false)
        }

        // 1. Red-zone hard block
        if (RED_COMMAND_REGEX.containsMatchIn(cmd)) {
            val decision = policyGuard.evaluate(PolicyAction.DispatchIntent("cmb.pb", "金融/核心红区", cmd))
            val reason = (decision as? PolicyDecision.DenyRedZone)?.reason
                ?: "涉及银行/支付/验证码/密码等红区禁区，请直接主屏人工操作。"
            return RouteResult.BlockedRedZone(reason)
        }

        // 2. Yellow irreversible action confirmation gate
        if (YELLOW_SEND_REGEX.containsMatchIn(cmd)) {
            val isOrder = cmd.contains("下单") || cmd.contains("外卖") || cmd.contains("美团")
            val pkg = if (isOrder) "com.sankuai.meituan" else "com.tencent.mm"
            val appName = if (isOrder) "美团" else "微信"
            val actionTitle = if (isOrder) "提交订单（不可逆）" else "发送消息（不可逆）"
            val draft = cmd.trim()
            val decision = policyGuard.evaluate(
                PolicyAction.YellowIrreversibleAction(pkg, appName, actionTitle, draft),
            )
            return when (decision) {
                is PolicyDecision.RequireConfirmation -> RouteResult.RequireYellowConfirmation(decision.request)
                is PolicyDecision.DenyRedZone -> RouteResult.BlockedRedZone(decision.reason)
                PolicyDecision.Allow -> RouteResult.FastLaneIntent(IntentAction.ShareDraftToApp(pkg, draft), actionTitle)
            }
        }

        // 3. Micro-App synthesis
        if (MICRO_APP_REGEX.containsMatchIn(cmd)) {
            val res = crystallizer.synthesizeFromPrompt(cmd, config)
            return RouteResult.SpawnMicroApp(res.microApp, res.note, res.usedRemoteLlm)
        }

        // 4. Green fast-lane intents
        NAVIGATE_REGEX.find(cmd)?.let { m ->
            val dest = m.groupValues[1].trim()
            if (dest.isNotBlank()) {
                policyGuard.evaluate(PolicyAction.DispatchIntent("com.autonavi.minimap", "高德地图", "导航去$dest"))
                return RouteResult.FastLaneIntent(IntentAction.Navigate(dest), "已派发导航快车道：$dest")
            }
        }

        ALARM_REGEX.find(cmd)?.let { m ->
            val hour = m.groupValues[1].ifBlank { m.groupValues[3] }.toIntOrNull()?.coerceIn(0, 23) ?: 8
            val minute = m.groupValues[2].ifBlank { m.groupValues[4] }.toIntOrNull()?.coerceIn(0, 59) ?: 0
            policyGuard.evaluate(PolicyAction.DispatchIntent("com.android.deskclock", "时钟", "设置闹钟 %02d:%02d".format(hour, minute)))
            return RouteResult.FastLaneIntent(
                IntentAction.SetAlarm(hour, minute, "Selenite 提醒"),
                "已派发闹钟 Intent：%02d:%02d".format(hour, minute),
            )
        }

        if (cmd.contains("日程") || cmd.contains("提醒我") || cmd.contains("加入日历")) {
            val title = cmd.replace(Regex("(帮我|添加|创建|加入|日程|日历|提醒我)"), "").trim().ifBlank { "Selenite 日程" }
            policyGuard.evaluate(PolicyAction.DispatchIntent("com.android.calendar", "日历", "写入日程：$title"))
            return RouteResult.FastLaneIntent(IntentAction.CreateCalendarEvent(title), "已派发日历 Intent：$title")
        }

        SEARCH_REGEX.find(cmd)?.let { m ->
            val q = m.groupValues[1].trim()
            if (q.isNotBlank()) {
                policyGuard.evaluate(PolicyAction.DispatchIntent("com.android.chrome", "浏览器", "网页检索：$q"))
                return RouteResult.FastLaneIntent(IntentAction.WebSearch(q), "已派发网页检索：$q")
            }
        }

        // 5. Fallback concise BYOM reply
        if (config.isConfigured) {
            val reply = llmClient.complete(
                config = config,
                systemPrompt = "你是 SeleniteOS（月光水晶系统）本地优先 AI 助手。请用极简中文回答（<= 120 字），不废话。",
                userPrompt = cmd,
                maxTokens = 260,
                jsonMode = false,
            )
            return reply.fold(
                onSuccess = { RouteResult.AssistantReply(it, usedRemoteLlm = true) },
                onFailure = { RouteResult.AssistantReply("模型请求失败：${it.message?.take(80)}", usedRemoteLlm = false) },
            )
        }

        return RouteResult.AssistantReply(
            "已识别为对话指令。到「设置 → BYOM 模型」填入 DeepSeek 或 OpenAI 兼容 Key 即可直接对话；也可以试试输入「导航去虹桥火车站」或「做个 4 人 AA 分账」。",
            usedRemoteLlm = false,
        )
    }

    companion object {
        private val RED_COMMAND_REGEX = Regex("(银行|转账|查余额|余额|付款码|收银台|验证码|密码|个人所得税|12306)")
        private val YELLOW_SEND_REGEX = Regex("(发微信|发消息|给.{1,8}发|下单|点外卖|提交订单|发群消息)")
        private val MICRO_APP_REGEX = Regex("(做个|生成|建一个|分账|AA|番茄钟|打卡|喝水|饮水|行程|清单|微应用)", RegexOption.IGNORE_CASE)
        private val NAVIGATE_REGEX = Regex("(?:导航去|导航到|路线去|怎么去)\\s*(.+)")
        private val ALARM_REGEX = Regex("(\\d{1,2})\\s*[:点时]\\s*(\\d{0,2})\\s*(?:分)?\\s*(?:的)?闹钟|闹钟\\s*(\\d{1,2})\\s*[:点时]\\s*(\\d{0,2})")
        private val SEARCH_REGEX = Regex("^(?:搜索|查一下|搜)\\s*(.+)")
    }
}
