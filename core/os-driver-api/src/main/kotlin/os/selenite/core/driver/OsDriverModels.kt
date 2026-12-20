package os.selenite.core.driver

import kotlinx.serialization.Serializable

/**
 * Describes what the underlying OS driver implementation supports.
 * Upper layers (UI shell & AI brain) gracefully adapt between
 * rootless Android APK (Form 1) and custom AOSP system service (Form 2).
 */
@Serializable
data class DriverCapabilities(
    val supportsBackgroundWorkspace: Boolean,
    val supportsSystemUiControl: Boolean,
    val supportsNativeGestures: Boolean,
    val supportsDeepLinkRouting: Boolean,
    val supportsNotificationStream: Boolean,
    val supportsOptionalShizuku: Boolean,
)

/**
 * Dual running modes to handle OEM ROM gesture restrictions (e.g. Xiaomi HyperOS).
 */
@Serializable
enum class ShellRunMode {
    /** Replaces default home screen (recommended for OnePlus / Pixel / AOSP). */
    FULL_LAUNCHER,
    /** Keeps OEM launcher & full-screen gestures; uses edge prism + AppWidget (recommended for Xiaomi). */
    COMPANION_CAPSULE,
}

@Serializable
data class InstalledAppInfo(
    val packageName: String,
    val label: String,
    val pinyinInitials: String = "",
    val categoryHint: String? = null,
)

@Serializable
data class IncomingNotification(
    val id: String,
    val packageName: String,
    val appLabel: String,
    val title: String,
    val text: String,
    val timestampMillis: Long,
    val isOngoing: Boolean = false,
    val category: String? = null,
)

@Serializable
data class PrismShard(
    val id: String,
    val sourcePackage: String,
    val sourceLabel: String,
    val contentLabel: String,
    val text: String,
    val createdAtMillis: Long,
)

sealed interface IntentAction {
    data class LaunchApp(val packageName: String) : IntentAction
    data class Navigate(val destination: String) : IntentAction
    data class CreateCalendarEvent(val title: String, val timeHint: String = "") : IntentAction
    data class SetAlarm(val hour: Int, val minute: Int, val label: String = "") : IntentAction
    data class WebSearch(val query: String) : IntentAction
    data class OpenUrl(val url: String) : IntentAction
    data class ShareDraftToApp(val packageName: String, val text: String) : IntentAction
    data class CopyToClipboard(val label: String, val text: String) : IntentAction
}

sealed interface IntentDispatchResult {
    data class Success(val message: String) : IntentDispatchResult
    data class FallbackUsed(val message: String) : IntentDispatchResult
    data class Failed(val reason: String) : IntentDispatchResult
}

/**
 * Unified abstraction separating SeleniteOS core logic from OS-specific privileges.
 * Form 1: RootlessOsDriver (shell-android/driver-rootless)
 * Form 2: NativeAospOsDriver (aosp-system/driver-native)
 */
interface OsDriver {
    val capabilities: DriverCapabilities

    suspend fun listInstalledApps(): List<InstalledAppInfo>
    suspend fun dispatchIntent(action: IntentAction): IntentDispatchResult
    fun copyToClipboard(label: String, text: String): Boolean
    fun readClipboardText(): String?

    fun hasNotificationAccess(): Boolean
    fun hasOverlayPermission(): Boolean
    fun isDefaultHomeLauncher(): Boolean
}
