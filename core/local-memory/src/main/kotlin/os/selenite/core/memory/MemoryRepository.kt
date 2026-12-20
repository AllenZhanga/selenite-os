package os.selenite.core.memory

import kotlinx.serialization.Serializable
import os.selenite.core.driver.PrismShard
import os.selenite.core.driver.ShellRunMode
import os.selenite.core.safety.AuditEvent
import os.selenite.core.safety.NotificationAlchemySnapshot
import os.selenite.core.safety.SafetyZone

@Serializable
enum class ThemeMode {
    SYSTEM,
    LIGHT,
    DARK,
}

@Serializable
data class SelenitePersistedState(
    val runMode: ShellRunMode = ShellRunMode.FULL_LAUNCHER,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val focusMode: Boolean = false,
    val autoCleanAbsorbedInFocus: Boolean = false,
    val edgeOverlayEnabled: Boolean = false,
    val zoneOverrides: Map<String, SafetyZone> = emptyMap(),
    val activeMicroApps: List<CrystalMicroApp> = emptyList(),
    val archivedCrystals: List<ArchivedCrystal> = emptyList(),
    val prismShards: List<PrismShard> = emptyList(),
    val alchemySnapshot: NotificationAlchemySnapshot = NotificationAlchemySnapshot(),
    val auditLogs: List<AuditEvent> = emptyList(),
)

interface MemoryRepository {
    fun loadState(): SelenitePersistedState
    fun saveState(state: SelenitePersistedState)
}

class InMemoryRepository(
    initial: SelenitePersistedState = SelenitePersistedState(),
) : MemoryRepository {
    private var current = initial

    @Synchronized
    override fun loadState(): SelenitePersistedState = current

    @Synchronized
    override fun saveState(state: SelenitePersistedState) {
        current = state
    }
}
