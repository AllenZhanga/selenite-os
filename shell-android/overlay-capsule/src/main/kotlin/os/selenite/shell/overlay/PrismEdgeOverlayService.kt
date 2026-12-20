package os.selenite.shell.overlay

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.util.TypedValue
import android.view.Gravity
import android.view.WindowManager
import android.widget.TextView
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import os.selenite.shell.driver.SeleniteRuntimeHub

/**
 * Optional floating edge handle ("月光光棱边条") powered by SYSTEM_ALERT_WINDOW.
 * Tailored for Xiaomi HyperOS Companion Mode and cross-app Prism Drop access.
 */
class PrismEdgeOverlayService : Service() {

    private var windowManager: WindowManager? = null
    private var edgeView: TextView? = null
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    override fun onCreate() {
        super.onCreate()
        if (!Settings.canDrawOverlays(this)) {
            stopSelf()
            return
        }
        startForegroundNotification()
        attachEdgeHandle()
        observeShardCount()
    }

    private fun startForegroundNotification() {
        val channelId = "selenite_edge_prism"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(NotificationManager::class.java)
            val channel = NotificationChannel(
                channelId,
                "光棱边缘胶囊",
                NotificationManager.IMPORTANCE_MIN,
            ).apply {
                description = "保持侧边月光光棱胶囊轻盈常驻"
                setShowBadge(false)
            }
            nm.createNotificationChannel(channel)
        }
        val launch = packageManager.getLaunchIntentForPackage(packageName)?.apply {
            putExtra(EXTRA_OPEN_ROUTE, ROUTE_PRISM)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        }
        val pi = PendingIntent.getActivity(
            this,
            101,
            launch ?: Intent(),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notif = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Notification.Builder(this, channelId)
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(this)
        }
            .setContentTitle("SeleniteOS 光棱胶囊运行中")
            .setContentText("点击打开光棱剪切池")
            .setSmallIcon(android.R.drawable.ic_menu_compass)
            .setContentIntent(pi)
            .setOngoing(true)
            .build()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(FOREGROUND_ID, notif, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(FOREGROUND_ID, notif)
        }
    }

    private fun attachEdgeHandle() {
        val wm = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        windowManager = wm

        val view = TextView(this).apply {
            text = "◇"
            setTextColor(0xFFEEF2FF.toInt())
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            gravity = Gravity.CENTER
            val hPad = dp(10)
            val vPad = dp(14)
            setPadding(hPad, vPad, dp(6), vPad)
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadii = floatArrayOf(
                    dp(18).toFloat(), dp(18).toFloat(),
                    0f, 0f,
                    0f, 0f,
                    dp(18).toFloat(), dp(18).toFloat(),
                )
                setColor(0xCC4F46E5.toInt())
                setStroke(dp(1), 0xAAE0E7FF.toInt())
            }
            setOnClickListener {
                val launch = packageManager.getLaunchIntentForPackage(packageName)?.apply {
                    putExtra(EXTRA_OPEN_ROUTE, ROUTE_PRISM)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                }
                if (launch != null) startActivity(launch)
            }
        }

        val layoutType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            layoutType,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.END or Gravity.CENTER_VERTICAL
            y = -dp(20)
        }

        runCatching {
            wm.addView(view, params)
            edgeView = view
        }
    }

    private fun observeShardCount() {
        val hub = SeleniteRuntimeHub.getInstance(applicationContext)
        serviceScope.launch {
            hub.state.collectLatest { st ->
                val count = st.prismShards.size
                edgeView?.text = if (count > 0) "◇\n$count" else "◇"
            }
        }
    }

    override fun onDestroy() {
        serviceScope.cancel()
        edgeView?.let { v ->
            runCatching { windowManager?.removeView(v) }
        }
        edgeView = null
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun dp(value: Int): Int =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, value.toFloat(), resources.displayMetrics).toInt()

    companion object {
        const val FOREGROUND_ID = 7001
        const val EXTRA_OPEN_ROUTE = "os.selenite.extra.OPEN_ROUTE"
        const val ROUTE_HOME = "home"
        const val ROUTE_PRISM = "prism"

        fun start(context: Context) {
            if (!Settings.canDrawOverlays(context)) return
            val intent = Intent(context, PrismEdgeOverlayService::class.java)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, PrismEdgeOverlayService::class.java))
        }
    }
}
