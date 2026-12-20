package os.selenite.shell.driver

import android.app.role.RoleManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.AlarmClock
import android.provider.CalendarContract
import android.provider.Settings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import os.selenite.core.driver.DriverCapabilities
import os.selenite.core.driver.InstalledAppInfo
import os.selenite.core.driver.IntentAction
import os.selenite.core.driver.IntentDispatchResult
import os.selenite.core.driver.OsDriver

/**
 * Form 1 rootless Android implementation of OsDriver.
 * Uses only standard Android Roles, Intents, DeepLinks, Clipboard, and NotificationListener.
 */
class RootlessOsDriver(
    context: Context,
) : OsDriver {

    private val appContext = context.applicationContext

    override val capabilities: DriverCapabilities = DriverCapabilities(
        supportsBackgroundWorkspace = false,
        supportsSystemUiControl = false,
        supportsNativeGestures = false,
        supportsDeepLinkRouting = true,
        supportsNotificationStream = true,
        supportsOptionalShizuku = false,
    )

    override suspend fun listInstalledApps(): List<InstalledAppInfo> = withContext(Dispatchers.IO) {
        val pm = appContext.packageManager
        val launcherIntent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }
        val resolved = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.queryIntentActivities(launcherIntent, PackageManager.ResolveInfoFlags.of(0))
        } else {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(launcherIntent, 0)
        }

        resolved
            .mapNotNull { info ->
                val pkg = info.activityInfo?.packageName ?: return@mapNotNull null
                if (pkg == appContext.packageName) return@mapNotNull null
                val label = info.loadLabel(pm)?.toString().orEmpty().ifBlank { pkg }
                InstalledAppInfo(
                    packageName = pkg,
                    label = label,
                    pinyinInitials = PinyinSearchHelper.initialsFor(label),
                )
            }
            .distinctBy { it.packageName }
            .sortedBy { it.label.lowercase() }
    }

    override suspend fun dispatchIntent(action: IntentAction): IntentDispatchResult = withContext(Dispatchers.Main) {
        try {
            when (action) {
                is IntentAction.LaunchApp -> {
                    val launch = appContext.packageManager.getLaunchIntentForPackage(action.packageName)
                        ?: return@withContext IntentDispatchResult.Failed("未找到可启动入口：${action.packageName}")
                    launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    appContext.startActivity(launch)
                    IntentDispatchResult.Success("已打开 ${action.packageName}")
                }

                is IntentAction.Navigate -> {
                    val encoded = Uri.encode(action.destination)
                    val amapIntent = Intent(
                        Intent.ACTION_VIEW,
                        Uri.parse("androidamap://poi?sourceApplication=SeleniteOS&keywords=$encoded&dev=0"),
                    ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    if (amapIntent.resolveActivity(appContext.packageManager) != null) {
                        appContext.startActivity(amapIntent)
                        IntentDispatchResult.Success("已通过高德地图导航：${action.destination}")
                    } else {
                        val geoIntent = Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q=$encoded"))
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        if (geoIntent.resolveActivity(appContext.packageManager) != null) {
                            appContext.startActivity(geoIntent)
                            IntentDispatchResult.FallbackUsed("已通过通用地图 Intent 打开：${action.destination}")
                        } else {
                            val web = Intent(Intent.ACTION_VIEW, Uri.parse("https://uri.amap.com/search?keyword=$encoded"))
                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            appContext.startActivity(web)
                            IntentDispatchResult.FallbackUsed("设备无地图 App，已转至网页检索路线：${action.destination}")
                        }
                    }
                }

                is IntentAction.CreateCalendarEvent -> {
                    val calIntent = Intent(Intent.ACTION_INSERT)
                        .setData(CalendarContract.Events.CONTENT_URI)
                        .putExtra(CalendarContract.Events.TITLE, action.title)
                        .putExtra(CalendarContract.Events.DESCRIPTION, action.timeHint)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    appContext.startActivity(calIntent)
                    IntentDispatchResult.Success("已打开系统日历创建：${action.title}")
                }

                is IntentAction.SetAlarm -> {
                    val alarmIntent = Intent(AlarmClock.ACTION_SET_ALARM)
                        .putExtra(AlarmClock.EXTRA_HOUR, action.hour)
                        .putExtra(AlarmClock.EXTRA_MINUTES, action.minute)
                        .putExtra(AlarmClock.EXTRA_MESSAGE, action.label.ifBlank { "Selenite 闹钟" })
                        .putExtra(AlarmClock.EXTRA_SKIP_UI, false)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    appContext.startActivity(alarmIntent)
                    IntentDispatchResult.Success("已派发闹钟 %02d:%02d".format(action.hour, action.minute))
                }

                is IntentAction.WebSearch -> {
                    val searchIntent = Intent(Intent.ACTION_WEB_SEARCH)
                        .putExtra("query", action.query)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    if (searchIntent.resolveActivity(appContext.packageManager) != null) {
                        appContext.startActivity(searchIntent)
                        IntentDispatchResult.Success("已检索：${action.query}")
                    } else {
                        val url = "https://www.baidu.com/s?wd=${Uri.encode(action.query)}"
                        appContext.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                        IntentDispatchResult.FallbackUsed("已通过浏览器搜索：${action.query}")
                    }
                }

                is IntentAction.OpenUrl -> {
                    val urlIntent = Intent(Intent.ACTION_VIEW, Uri.parse(action.url))
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    appContext.startActivity(urlIntent)
                    IntentDispatchResult.Success("已打开链接")
                }

                is IntentAction.ShareDraftToApp -> {
                    copyToClipboard("Selenite 草稿", action.text)
                    val targetIntent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, action.text)
                        setPackage(action.packageName)
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    if (targetIntent.resolveActivity(appContext.packageManager) != null) {
                        appContext.startActivity(targetIntent)
                        IntentDispatchResult.Success("已带着草稿跳转目标应用，请由你本人确认发送")
                    } else {
                        val launch = appContext.packageManager.getLaunchIntentForPackage(action.packageName)
                        if (launch != null) {
                            launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            appContext.startActivity(launch)
                            IntentDispatchResult.FallbackUsed("草稿已复制剪贴板，请粘贴并手动发送")
                        } else {
                            IntentDispatchResult.FallbackUsed("目标应用未安装，草稿已复制到剪贴板")
                        }
                    }
                }

                is IntentAction.CopyToClipboard -> {
                    if (copyToClipboard(action.label, action.text)) {
                        IntentDispatchResult.Success("已复制到剪贴板")
                    } else {
                        IntentDispatchResult.Failed("复制失败")
                    }
                }
            }
        } catch (e: Exception) {
            IntentDispatchResult.Failed(e.message ?: "无法派发该系统 Intent")
        }
    }

    override fun copyToClipboard(label: String, text: String): Boolean = runCatching {
        val cm = appContext.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText(label, text))
        true
    }.getOrDefault(false)

    override fun readClipboardText(): String? = runCatching {
        val cm = appContext.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.primaryClip?.getItemAt(0)?.coerceToText(appContext)?.toString()?.takeIf { it.isNotBlank() }
    }.getOrNull()

    override fun hasNotificationAccess(): Boolean {
        val enabled = Settings.Secure.getString(appContext.contentResolver, "enabled_notification_listeners")
            .orEmpty()
        return enabled.contains(appContext.packageName)
    }

    override fun hasOverlayPermission(): Boolean = Settings.canDrawOverlays(appContext)

    override fun isDefaultHomeLauncher(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val rm = appContext.getSystemService(RoleManager::class.java)
            rm?.isRoleHeld(RoleManager.ROLE_HOME) == true
        } else {
            val home = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
            val resolved = appContext.packageManager.resolveActivity(home, PackageManager.MATCH_DEFAULT_ONLY)
            resolved?.activityInfo?.packageName == appContext.packageName
        }
    }
}
