package os.selenite.shell.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import os.selenite.core.ai.ByomConfig
import os.selenite.core.ai.ConnectionCheckResult
import os.selenite.core.ai.RouteResult
import os.selenite.core.driver.IncomingNotification
import os.selenite.core.driver.InstalledAppInfo
import os.selenite.core.driver.IntentAction
import os.selenite.core.driver.IntentDispatchResult
import os.selenite.core.driver.ShellRunMode
import os.selenite.core.memory.ArchivedCrystal
import os.selenite.core.memory.CrystalActionChip
import os.selenite.core.memory.CrystalBlock
import os.selenite.core.memory.CrystalMicroApp
import os.selenite.core.memory.CrystalTemplates
import os.selenite.core.memory.SelenitePersistedState
import os.selenite.core.memory.ThemeMode
import os.selenite.core.safety.ConfirmationRequest
import os.selenite.core.safety.PolicyDecision
import os.selenite.core.safety.SafetyZone
import os.selenite.shell.driver.SeleniteRuntimeHub
import os.selenite.shell.overlay.PrismEdgeOverlayService

enum class ShellTab(val label: String) {
    HOME("活桌面"),
    PRISM("光棱池"),
    DRAWER("应用"),
    SETTINGS("安全设置"),
}

data class SeleniteToast(
    val message: String,
    val undoArchiveId: String? = null,
    val isWarningOrError: Boolean = false,
)

class SeleniteViewModel(application: Application) : AndroidViewModel(application) {

    val hub: SeleniteRuntimeHub = SeleniteRuntimeHub.getInstance(application)
    val state: StateFlow<SelenitePersistedState> = hub.state
    val byomConfig: StateFlow<ByomConfig> = hub.byomConfig

    private val _selectedTab = MutableStateFlow(ShellTab.HOME)
    val selectedTab: StateFlow<ShellTab> = _selectedTab.asStateFlow()

    private val _installedApps = MutableStateFlow<List<InstalledAppInfo>>(emptyList())
    val installedApps: StateFlow<List<InstalledAppInfo>> = _installedApps.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _pendingConfirmation = MutableStateFlow<ConfirmationRequest?>(null)
    val pendingConfirmation: StateFlow<ConfirmationRequest?> = _pendingConfirmation.asStateFlow()

    private val _connectionCheck = MutableStateFlow<ConnectionCheckResult?>(null)
    val connectionCheck: StateFlow<ConnectionCheckResult?> = _connectionCheck.asStateFlow()

    private val _toast = MutableStateFlow<SeleniteToast?>(null)
    val toast: StateFlow<SeleniteToast?> = _toast.asStateFlow()

    private val _assistantReply = MutableStateFlow<String?>(null)
    val assistantReply: StateFlow<String?> = _assistantReply.asStateFlow()

    private val _lastArchived = MutableStateFlow<ArchivedCrystal?>(null)
    val lastArchived: StateFlow<ArchivedCrystal?> = _lastArchived.asStateFlow()

    private val _permissionCheckTick = MutableStateFlow(0)
    val permissionCheckTick: StateFlow<Int> = _permissionCheckTick.asStateFlow()

    init {
        refreshInstalledApps()
        startCountdownTicker()
    }

    fun selectTab(tab: ShellTab) {
        _selectedTab.value = tab
    }

    fun openRouteFromIntent(route: String?) {
        when (route) {
            PrismEdgeOverlayService.ROUTE_PRISM -> _selectedTab.value = ShellTab.PRISM
            PrismEdgeOverlayService.ROUTE_HOME -> _selectedTab.value = ShellTab.HOME
        }
    }

    fun refreshInstalledApps() {
        _permissionCheckTick.value += 1
        viewModelScope.launch {
            _installedApps.value = hub.osDriver.listInstalledApps()
        }
    }

    fun clearToast() {
        _toast.value = null
    }

    fun dismissAssistantReply() {
        _assistantReply.value = null
    }

    fun toggleFocusMode() {
        hub.toggleFocusMode()
        val active = hub.state.value.focusMode
        showToast(if (active) "✦ 已开启晶体专注结界：仅放行紧急与红区" else "◇ 已切回日常态")
    }

    fun simulateNoiseBurst() {
        val now = System.currentTimeMillis()
        hub.processIncomingNotification(
            IncomingNotification(
                id = "sim-chat-$now",
                packageName = "com.tencent.mm",
                appLabel = "微信",
                title = "摸鱼群（12条新消息）",
                text = "哈哈哈中午吃啥呀",
                timestampMillis = now,
            ),
        )
        hub.processIncomingNotification(
            IncomingNotification(
                id = "sim-promo-$now",
                packageName = "com.taobao.taobao",
                appLabel = "淘宝",
                title = "限时满减大促",
                text = "领券立减50元，秒杀最后2小时",
                timestampMillis = now,
            ),
        )
        showToast("已静默吸收 +2 条噪音（共 ${hub.state.value.alchemySnapshot.totalAbsorbedNoise} 条）")
    }

    fun simulateUrgentDelivery() {
        val now = System.currentTimeMillis()
        hub.processIncomingNotification(
            IncomingNotification(
                id = "sim-urgent-$now",
                packageName = "com.sankuai.meituan",
                appLabel = "美团",
                title = "外卖已送达",
                text = "骑手已放在外卖柜 3 号格，请及时取餐",
                timestampMillis = now,
            ),
        )
        showToast("⚡ 紧急穿透：外卖已送达")
    }

    fun simulateRedOtpBypass() {
        val now = System.currentTimeMillis()
        hub.processIncomingNotification(
            IncomingNotification(
                id = "sim-otp-$now",
                packageName = "cmb.pb",
                appLabel = "招商银行",
                title = "动账与验证码",
                text = "验证码 849201，尾号 1234 消费提醒",
                timestampMillis = now,
            ),
        )
        showToast("红区直通：招行通知原样放行，AI 零读取零摄入", isError = true)
    }

    fun copyPickupCode(code: String) {
        val ok = hub.osDriver.copyToClipboard("取件码", code)
        showToast(if (ok) "已复制取件码 $code" else "复制失败")
    }

    fun togglePickupPicked(id: String) {
        hub.togglePickupPicked(id)
    }

    fun dismissUrgent(id: String) {
        hub.dismissUrgent(id)
    }

    fun spawnTemplate(kind: String) {
        val app = when (kind) {
            "aa" -> CrystalTemplates.aaBillSplitTemplate()
            "pomodoro" -> CrystalTemplates.pomodoroTemplate()
            "water" -> CrystalTemplates.hydrationTemplate()
            else -> CrystalTemplates.tokyoTripTemplate()
        }
        hub.addMicroApp(app)
        showToast("✦ 已在活桌面结晶「${app.title}」")
    }

    fun updateMicroApp(app: CrystalMicroApp) {
        hub.updateMicroApp(app)
    }

    fun archiveMicroApp(appId: String) {
        val archived = hub.archiveMicroApp(appId)
        if (archived != null) {
            _lastArchived.value = archived
            _toast.value = SeleniteToast(
                message = "已归档「${archived.title}」，桌面已恢复纯净",
                undoArchiveId = archived.id,
            )
        }
    }

    fun restoreArchived(archiveId: String) {
        hub.restoreArchived(archiveId)
        _lastArchived.value = null
        showToast("已恢复晶体微应用")
    }

    fun deleteArchived(archiveId: String) {
        hub.deleteArchived(archiveId)
    }

    fun handleCrystalActionChip(chip: CrystalActionChip) {
        viewModelScope.launch {
            val action = when (chip.actionType) {
                "navigate" -> IntentAction.Navigate(chip.payload)
                "calendar" -> IntentAction.CreateCalendarEvent(chip.payload)
                "alarm" -> IntentAction.SetAlarm(9, 0, chip.payload)
                "search" -> IntentAction.WebSearch(chip.payload)
                else -> IntentAction.CopyToClipboard(chip.label, chip.payload)
            }
            val result = hub.osDriver.dispatchIntent(action)
            val msg = when (result) {
                is IntentDispatchResult.Success -> result.message
                is IntentDispatchResult.FallbackUsed -> result.message
                is IntentDispatchResult.Failed -> result.reason
            }
            showToast(msg)
        }
    }

    fun submitCommand(command: String) {
        val text = command.trim()
        if (text.isEmpty()) return
        viewModelScope.launch {
            _isBusy.value = true
            try {
                when (val result = hub.intentRouter.route(text, hub.byomConfig.value)) {
                    is RouteResult.BlockedRedZone -> {
                        _assistantReply.value = "🔴 ${result.reason}"
                        showToast("红区指令已硬拦截", isError = true)
                    }
                    is RouteResult.RequireYellowConfirmation -> {
                        _pendingConfirmation.value = result.request
                    }
                    is RouteResult.SpawnMicroApp -> {
                        hub.addMicroApp(result.microApp)
                        _assistantReply.value = "✦ 已生成「${result.microApp.title}」：${result.note}"
                        showToast("已钉到活桌面：${result.microApp.title}")
                    }
                    is RouteResult.FastLaneIntent -> {
                        val dispatch = hub.osDriver.dispatchIntent(result.action)
                        val detail = when (dispatch) {
                            is IntentDispatchResult.Success -> dispatch.message
                            is IntentDispatchResult.FallbackUsed -> dispatch.message
                            is IntentDispatchResult.Failed -> dispatch.reason
                        }
                        _assistantReply.value = "🟢 ${result.summary}\n$detail"
                        showToast(result.summary)
                    }
                    is RouteResult.AssistantReply -> {
                        _assistantReply.value = result.text
                    }
                }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun cancelConfirmation() {
        _pendingConfirmation.value = null
        showToast("已取消黄区操作")
    }

    fun confirmYellowAction() {
        val req = _pendingConfirmation.value ?: return
        _pendingConfirmation.value = null
        viewModelScope.launch {
            val res = hub.osDriver.dispatchIntent(IntentAction.ShareDraftToApp(req.packageName, req.draftPreview))
            val msg = when (res) {
                is IntentDispatchResult.Success -> res.message
                is IntentDispatchResult.FallbackUsed -> res.message
                is IntentDispatchResult.Failed -> res.reason
            }
            showToast(msg)
        }
    }

    fun captureClipboardToPrism() {
        val clip = hub.osDriver.readClipboardText()
        if (clip.isNullOrBlank()) {
            showToast("剪贴板为空，请先复制文本或使用下方示例碎片", isError = true)
            return
        }
        val decision = hub.collectPrismShard("android.clipboard", "剪贴板", "复制碎片", clip)
        if (decision is PolicyDecision.Allow) {
            showToast("◇ 已吸入剪贴板碎片（共 ${hub.state.value.prismShards.size} 颗）")
        }
    }

    fun addDemoShard(sourcePkg: String, sourceLabel: String, contentLabel: String, text: String) {
        val decision = hub.collectPrismShard(sourcePkg, sourceLabel, contentLabel, text)
        when (decision) {
            PolicyDecision.Allow -> showToast("◇ 已吸入光棱：$sourceLabel（共 ${hub.state.value.prismShards.size} 颗）")
            is PolicyDecision.DenyRedZone -> showToast("⛔ ${decision.reason}", isError = true)
            is PolicyDecision.RequireConfirmation -> Unit
        }
    }

    fun removeShard(id: String) = hub.removeShard(id)

    fun crystallizeShardsToHome() {
        val shards = hub.state.value.prismShards
        if (shards.isEmpty()) {
            showToast("光棱池为空，先吸入几颗碎片吧", isError = true)
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            try {
                val result = hub.prismCrystallizer.crystallizeShards(shards, hub.byomConfig.value)
                hub.addMicroApp(result.microApp)
                hub.clearShards()
                _selectedTab.value = ShellTab.HOME
                showToast("✦ ${result.note}")
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun launchApp(app: InstalledAppInfo) {
        val rule = hub.zoneClassifier.classify(app.packageName, app.label)
        viewModelScope.launch {
            val res = hub.osDriver.dispatchIntent(IntentAction.LaunchApp(app.packageName))
            if (rule.zone == SafetyZone.RED) {
                showToast("主屏人工打开红区「${app.label}」，光棱已自动休眠", isError = true)
            } else if (res is IntentDispatchResult.Failed) {
                showToast(res.reason, isError = true)
            }
        }
    }

    fun saveByomConfig(config: ByomConfig) {
        hub.updateByomConfig(config)
        showToast("已加密保存至 Android Keystore")
    }

    fun testByomConnection(config: ByomConfig) {
        viewModelScope.launch {
            _isBusy.value = true
            _connectionCheck.value = null
            try {
                val res = hub.llmClient.testConnection(config)
                _connectionCheck.value = res
                if (res.success) {
                    hub.updateByomConfig(config)
                }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun setRunMode(mode: ShellRunMode) {
        hub.setRunMode(mode)
        showToast(
            if (mode == ShellRunMode.FULL_LAUNCHER) "已切换为完整桌面模式（推荐一加 / Pixel）"
            else "已切换为伴侣胶囊模式（推荐小米澎湃 OS）",
        )
    }

    fun setThemeMode(mode: ThemeMode) = hub.setThemeMode(mode)

    fun setAutoCleanAbsorbed(enabled: Boolean) = hub.setAutoCleanAbsorbedInFocus(enabled)

    fun setEdgeOverlayEnabled(enabled: Boolean) {
        hub.setEdgeOverlayEnabled(enabled)
        if (enabled && hub.osDriver.hasOverlayPermission()) {
            PrismEdgeOverlayService.start(getApplication())
            showToast("侧边月光光棱胶囊已启动")
        } else {
            PrismEdgeOverlayService.stop(getApplication())
            if (enabled) showToast("请先授予悬浮窗权限", isError = true)
        }
    }

    fun setZoneOverride(pkg: String, zone: SafetyZone) {
        val result = hub.setZoneOverride(pkg, zone)
        result.fold(
            onSuccess = { showToast("分区已更新") },
            onFailure = { showToast(it.message ?: "不可修改", isError = true) },
        )
    }

    fun clearAuditLogs() {
        hub.clearAuditLogs()
        showToast("已清空本地审计日志")
    }

    private fun startCountdownTicker() {
        viewModelScope.launch {
            while (true) {
                delay(1000L)
                val current = hub.state.value.activeMicroApps
                val hasRunning = current.any { app ->
                    app.blocks.any { it is CrystalBlock.CountdownTimerBlock && it.running && it.remainingSeconds > 0 }
                }
                if (!hasRunning) continue
                current.forEach { app ->
                    var changed = false
                    val updatedBlocks = app.blocks.map { block ->
                        if (block is CrystalBlock.CountdownTimerBlock && block.running && block.remainingSeconds > 0) {
                            changed = true
                            val nextSec = (block.remainingSeconds - 1).coerceAtLeast(0)
                            block.copy(remainingSeconds = nextSec, running = nextSec > 0)
                        } else {
                            block
                        }
                    }
                    if (changed) hub.updateMicroApp(app.copy(blocks = updatedBlocks))
                }
            }
        }
    }

    private fun showToast(message: String, isError: Boolean = false) {
        _toast.value = SeleniteToast(message = message, isWarningOrError = isError)
    }
}
