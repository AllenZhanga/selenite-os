package os.selenite.shell.overlay

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import os.selenite.shell.driver.SeleniteRuntimeHub

/**
 * Native AppWidget showing Notification Alchemy digest, active micro-app count,
 * and quick-tap jump into Home / Prism Drop.
 * Ideal for Xiaomi HyperOS Companion Mode where full-screen gestures stay on OEM launcher.
 */
class SeleniteNowWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) {
        val hub = SeleniteRuntimeHub.getInstance(context)
        val st = hub.state.value
        val noise = st.alchemySnapshot.totalAbsorbedNoise
        val shards = st.prismShards.size
        val appsCount = st.activeMicroApps.size
        val highlight = st.alchemySnapshot.latestHighlight

        appWidgetIds.forEach { widgetId ->
            val views = RemoteViews(context.packageName, R.layout.widget_selenite_now)
            views.setTextViewText(R.id.widget_title, "◇ Selenite Now")
            views.setTextViewText(R.id.widget_stats, "炼金 $noise · 微应用 $appsCount · 光棱 $shards")
            views.setTextViewText(R.id.widget_highlight, highlight)

            val homeIntent = context.packageManager.getLaunchIntentForPackage(context.packageName)?.apply {
                putExtra(PrismEdgeOverlayService.EXTRA_OPEN_ROUTE, PrismEdgeOverlayService.ROUTE_HOME)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            }
            val prismIntent = context.packageManager.getLaunchIntentForPackage(context.packageName)?.apply {
                putExtra(PrismEdgeOverlayService.EXTRA_OPEN_ROUTE, PrismEdgeOverlayService.ROUTE_PRISM)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            }

            homeIntent?.let {
                val pi = PendingIntent.getActivity(
                    context,
                    widgetId * 2,
                    it,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                )
                views.setOnClickPendingIntent(R.id.widget_btn_home, pi)
                views.setOnClickPendingIntent(R.id.widget_root, pi)
            }
            prismIntent?.let {
                val pi = PendingIntent.getActivity(
                    context,
                    widgetId * 2 + 1,
                    it,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                )
                views.setOnClickPendingIntent(R.id.widget_btn_prism, pi)
            }
            appWidgetManager.updateAppWidget(widgetId, views)
        }
    }

    companion object {
        fun refreshAll(context: Context) {
            val mgr = AppWidgetManager.getInstance(context)
            val ids = mgr.getAppWidgetIds(ComponentName(context, SeleniteNowWidgetProvider::class.java))
            if (ids.isEmpty()) return
            val intent = Intent(context, SeleniteNowWidgetProvider::class.java).apply {
                action = AppWidgetManager.ACTION_APPWIDGET_UPDATE
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids)
            }
            context.sendBroadcast(intent)
        }
    }
}
