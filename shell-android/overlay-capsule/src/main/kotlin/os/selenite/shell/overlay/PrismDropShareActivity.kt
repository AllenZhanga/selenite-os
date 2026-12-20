package os.selenite.shell.overlay

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import os.selenite.core.safety.PolicyDecision
import os.selenite.shell.driver.SeleniteRuntimeHub

/**
 * Zero-flicker transparent ACTION_SEND share receiver for Prism Drop (光棱剪切池).
 * Strictly checks referrer package against Red-zone PolicyGuard before accepting any shard.
 */
class PrismDropShareActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val hub = SeleniteRuntimeHub.getInstance(applicationContext)
        val sourcePackage = referrer?.host
            ?: callingPackage
            ?: "unknown.share.source"
        val sourceLabel = resolveAppLabel(sourcePackage)

        val text = when (intent?.action) {
            Intent.ACTION_SEND -> {
                intent.getStringExtra(Intent.EXTRA_TEXT)
                    ?: intent.getCharSequenceExtra(Intent.EXTRA_TEXT)?.toString()
                    ?: intent.getStringExtra(Intent.EXTRA_SUBJECT)
            }
            Intent.ACTION_PROCESS_TEXT -> {
                intent.getCharSequenceExtra(Intent.EXTRA_PROCESS_TEXT)?.toString()
            }
            else -> null
        }?.trim().orEmpty()

        if (text.isBlank()) {
            Toast.makeText(this, "◇ 未检测到可收入光棱的文本内容", Toast.LENGTH_SHORT).show()
            finish()
            return
        }

        val contentLabel = when {
            text.contains("航班") || text.contains("起飞") || text.contains("高铁") -> "行程票务"
            text.contains("拉面") || text.contains("餐厅") || text.contains("咖啡") -> "美食攻略"
            text.contains("http://") || text.contains("https://") -> "网页链接"
            else -> "分享碎片"
        }

        val decision = hub.collectPrismShard(
            sourcePackage = sourcePackage,
            sourceLabel = sourceLabel,
            contentLabel = contentLabel,
            text = text,
        )

        val msg = when (decision) {
            PolicyDecision.Allow -> "◇ 已吸入光棱（当前 ${hub.state.value.prismShards.size} 颗碎片）"
            is PolicyDecision.DenyRedZone -> "⛔ 红区应用禁止采集碎片"
            is PolicyDecision.RequireConfirmation -> "⚠ 需人工确认后采集"
        }
        Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
        finish()
    }

    private fun resolveAppLabel(pkg: String): String {
        if (pkg == "unknown.share.source") return "外部分享"
        return runCatching {
            val info = packageManager.getApplicationInfo(pkg, 0)
            packageManager.getApplicationLabel(info).toString()
        }.getOrDefault(pkg.substringAfterLast('.'))
    }
}
