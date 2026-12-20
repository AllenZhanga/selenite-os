package os.selenite.shell.driver

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import os.selenite.core.driver.IncomingNotification
import os.selenite.core.safety.AlchemyOutcome

/**
 * Real NotificationListenerService powering SeleniteOS Notification Alchemy.
 * Strictly respects Red-zone & OTP zero-ingestion: Red notices are never read into AI memory.
 */
class SeleniteNotificationListenerService : NotificationListenerService() {

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        sbn ?: return
        if (sbn.packageName == packageName) return

        val extras = sbn.notification?.extras ?: return
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
        val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty()
        val bigText = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString().orEmpty()
        val body = if (bigText.length > text.length) bigText else text
        val appLabel = runCatching {
            val info = packageManager.getApplicationInfo(sbn.packageName, 0)
            packageManager.getApplicationLabel(info).toString()
        }.getOrDefault(sbn.packageName)

        val hub = SeleniteRuntimeHub.getInstance(applicationContext)
        val outcome = hub.processIncomingNotification(
            IncomingNotification(
                id = sbn.key,
                packageName = sbn.packageName,
                appLabel = appLabel,
                title = title,
                text = body,
                timestampMillis = sbn.postTime,
                isOngoing = sbn.isOngoing,
                category = sbn.notification?.category,
            ),
        )

        val current = hub.state.value
        if (outcome is AlchemyOutcome.AbsorbedNoise &&
            current.focusMode &&
            current.autoCleanAbsorbedInFocus &&
            !sbn.isOngoing
        ) {
            runCatching { cancelNotification(sbn.key) }
        }
    }
}
