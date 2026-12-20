package os.selenite.core.safety

import kotlinx.serialization.Serializable

@Serializable
enum class SafetyZone {
    GREEN,
    YELLOW,
    RED,
}

@Serializable
data class ZoneRule(
    val packageName: String,
    val zone: SafetyZone,
    val locked: Boolean,
    val reason: String,
)

@Serializable
enum class AuditStatus {
    ALLOWED,
    ABSORBED,
    PASSTHROUGH,
    RED_BYPASS,
    CONFIRM,
    BLOCKED,
    SHARD,
    CRYSTALLIZED,
}

@Serializable
data class AuditEvent(
    val id: String,
    val timestampMillis: Long,
    val status: AuditStatus,
    val zone: SafetyZone,
    val source: String,
    val detail: String,
)

fun interface AuditSink {
    fun record(event: AuditEvent)
}

class InMemoryAuditSink(private val maxSize: Int = 200) : AuditSink {
    private val items = ArrayDeque<AuditEvent>()

    @Synchronized
    override fun record(event: AuditEvent) {
        items.addFirst(event)
        while (items.size > maxSize) {
            items.removeLast()
        }
    }

    @Synchronized
    fun snapshot(): List<AuditEvent> = items.toList()

    @Synchronized
    fun clear() {
        items.clear()
    }

    @Synchronized
    fun replaceAll(events: List<AuditEvent>) {
        items.clear()
        events.take(maxSize).forEach { items.addLast(it) }
    }
}
