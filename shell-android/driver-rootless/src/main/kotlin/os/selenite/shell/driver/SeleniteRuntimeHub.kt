package os.selenite.shell.driver

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import os.selenite.core.ai.ByomConfig
import os.selenite.core.ai.IntentRouter
import os.selenite.core.ai.LocalCrystalSynthesizer
import os.selenite.core.ai.OpenAiCompatibleLlmClient
import os.selenite.core.ai.PrismCrystallizer
import os.selenite.core.driver.IncomingNotification
import os.selenite.core.driver.OsDriver
import os.selenite.core.driver.PrismShard
import os.selenite.core.driver.ShellRunMode
import os.selenite.core.memory.ArchivedCrystal
import os.selenite.core.memory.CrystalMicroApp
import os.selenite.core.memory.MicroAppSchemaParser
import os.selenite.core.memory.SelenitePersistedState
import os.selenite.core.memory.ThemeMode
import os.selenite.core.safety.AlchemyOutcome
import os.selenite.core.safety.AuditEvent
import os.selenite.core.safety.InMemoryAuditSink
import os.selenite.core.safety.NotificationAlchemyEngine
import os.selenite.core.safety.PolicyAction
import os.selenite.core.safety.PolicyDecision
import os.selenite.core.safety.PolicyGuard
import os.selenite.core.safety.SafetyZone
import os.selenite.core.safety.ZoneClassifier
import java.util.UUID

/**
 * Shared process-level runtime hub connecting Compose UI,
 * NotificationListenerService, PrismDropShareActivity, Overlay Service, and AppWidget.
 */
class SeleniteRuntimeHub private constructor(context: Context) {

    val appContext: Context = context.applicationContext
    val store = EncryptedJsonStateStore(appContext)
    val osDriver: OsDriver = RootlessOsDriver(appContext)

    private val initialState = store.loadState()
    val auditSink = InMemoryAuditSink(maxSize = 200).apply { replaceAll(initialState.auditLogs) }
    val zoneClassifier = ZoneClassifier(initialState.zoneOverrides)
    val policyGuard = PolicyGuard(zoneClassifier, auditSink)
    val alchemyEngine = NotificationAlchemyEngine(zoneClassifier, auditSink)
    val llmClient = OpenAiCompatibleLlmClient()
    val localSynthesizer = LocalCrystalSynthesizer()
    val prismCrystallizer = PrismCrystallizer(llmClient, localSynthesizer, policyGuard)
    val intentRouter = IntentRouter(policyGuard, prismCrystallizer, llmClient)

    private val _state = MutableStateFlow(initialState)
    val state: StateFlow<SelenitePersistedState> = _state.asStateFlow()

    private val _byomConfig = MutableStateFlow(store.loadByomConfig())
    val byomConfig: StateFlow<ByomConfig> = _byomConfig.asStateFlow()

    private var onWidgetRefresh: (() -> Unit)? = null

    fun setWidgetRefreshCallback(cb: () -> Unit) {
        onWidgetRefresh = cb
    }

    fun updateState(transform: (SelenitePersistedState) -> SelenitePersistedState) {
        _state.update { prev ->
            val next = transform(prev).copy(
                zoneOverrides = zoneClassifier.getOverridesSnapshot(),
                auditLogs = auditSink.snapshot(),
            )
            store.saveState(next)
            next
        }
        onWidgetRefresh?.invoke()
    }

    fun updateByomConfig(config: ByomConfig) {
        store.saveByomConfig(config)
        _byomConfig.value = config
    }

    fun processIncomingNotification(notification: IncomingNotification): AlchemyOutcome {
        var resultOutcome: AlchemyOutcome? = null
        updateState { prev ->
            val (outcome, nextSnap) = alchemyEngine.process(notification, prev.alchemySnapshot, prev.focusMode)
            resultOutcome = outcome
            prev.copy(alchemySnapshot = nextSnap)
        }
        return resultOutcome!!
    }

    fun collectPrismShard(
        sourcePackage: String,
        sourceLabel: String,
        contentLabel: String,
        text: String,
    ): PolicyDecision {
        val decision = policyGuard.evaluate(PolicyAction.CollectShard(sourcePackage, sourceLabel, contentLabel))
        if (decision is PolicyDecision.Allow) {
            val shard = PrismShard(
                id = UUID.randomUUID().toString(),
                sourcePackage = sourcePackage,
                sourceLabel = sourceLabel,
                contentLabel = contentLabel,
                text = text.trim().take(280),
                createdAtMillis = System.currentTimeMillis(),
            )
            updateState { prev ->
                prev.copy(prismShards = (listOf(shard) + prev.prismShards).take(24))
            }
        } else {
            updateState { it }
        }
        return decision
    }

    fun removeShard(shardId: String) {
        updateState { prev -> prev.copy(prismShards = prev.prismShards.filterNot { it.id == shardId }) }
    }

    fun clearShards() {
        updateState { prev -> prev.copy(prismShards = emptyList()) }
    }

    fun addMicroApp(app: CrystalMicroApp) {
        updateState { prev ->
            prev.copy(activeMicroApps = listOf(app) + prev.activeMicroApps.filterNot { it.id == app.id })
        }
    }

    fun updateMicroApp(app: CrystalMicroApp) {
        updateState { prev ->
            prev.copy(activeMicroApps = prev.activeMicroApps.map { if (it.id == app.id) app else it })
        }
    }

    fun archiveMicroApp(appId: String): ArchivedCrystal? {
        var archived: ArchivedCrystal? = null
        updateState { prev ->
            val target = prev.activeMicroApps.firstOrNull { it.id == appId } ?: return@updateState prev
            val arch = MicroAppSchemaParser.toArchiveSummary(target)
            archived = arch
            prev.copy(
                activeMicroApps = prev.activeMicroApps.filterNot { it.id == appId },
                archivedCrystals = (listOf(arch) + prev.archivedCrystals).take(30),
            )
        }
        return archived
    }

    fun restoreArchived(archiveId: String) {
        updateState { prev ->
            val target = prev.archivedCrystals.firstOrNull { it.id == archiveId } ?: return@updateState prev
            val restored = MicroAppSchemaParser.parseAndValidate(target.snapshotJson).getOrNull()
                ?: return@updateState prev
            prev.copy(
                activeMicroApps = listOf(restored) + prev.activeMicroApps,
                archivedCrystals = prev.archivedCrystals.filterNot { it.id == archiveId },
            )
        }
    }

    fun deleteArchived(archiveId: String) {
        updateState { prev ->
            prev.copy(archivedCrystals = prev.archivedCrystals.filterNot { it.id == archiveId })
        }
    }

    fun toggleFocusMode() {
        updateState { prev -> prev.copy(focusMode = !prev.focusMode) }
    }

    fun setRunMode(mode: ShellRunMode) {
        updateState { prev -> prev.copy(runMode = mode) }
    }

    fun setThemeMode(mode: ThemeMode) {
        updateState { prev -> prev.copy(themeMode = mode) }
    }

    fun setEdgeOverlayEnabled(enabled: Boolean) {
        updateState { prev -> prev.copy(edgeOverlayEnabled = enabled) }
    }

    fun setAutoCleanAbsorbedInFocus(enabled: Boolean) {
        updateState { prev -> prev.copy(autoCleanAbsorbedInFocus = enabled) }
    }

    fun setZoneOverride(packageName: String, zone: SafetyZone): Result<Unit> {
        val result = zoneClassifier.setUserOverride(packageName, zone)
        if (result.isSuccess) {
            updateState { it }
        }
        return result.map { }
    }

    fun togglePickupPicked(pickupId: String) {
        updateState { prev ->
            val updated = prev.alchemySnapshot.pickupCodes.map {
                if (it.id == pickupId) it.copy(picked = !it.picked) else it
            }
            prev.copy(alchemySnapshot = prev.alchemySnapshot.copy(pickupCodes = updated))
        }
    }

    fun dismissUrgent(urgentId: String) {
        updateState { prev ->
            prev.copy(
                alchemySnapshot = prev.alchemySnapshot.copy(
                    urgentItems = prev.alchemySnapshot.urgentItems.filterNot { it.id == urgentId },
                ),
            )
        }
    }

    fun clearAuditLogs() {
        auditSink.clear()
        updateState { prev -> prev.copy(auditLogs = emptyList()) }
    }

    fun recordAudit(event: AuditEvent) {
        auditSink.record(event)
        updateState { it }
    }

    companion object {
        @Volatile
        private var instance: SeleniteRuntimeHub? = null

        fun getInstance(context: Context): SeleniteRuntimeHub {
            return instance ?: synchronized(this) {
                instance ?: SeleniteRuntimeHub(context).also { instance = it }
            }
        }
    }
}
