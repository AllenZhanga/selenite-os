package os.selenite.shell.overlay

import android.app.Activity
import android.content.Intent
import android.os.Bundle

/**
 * Handles system ACTION_ASSIST invocations (ROLE_ASSISTANT entry point)
 * by routing cleanly to SeleniteOS main shell.
 */
class SeleniteAssistActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val launch = packageManager.getLaunchIntentForPackage(packageName)?.apply {
            putExtra(PrismEdgeOverlayService.EXTRA_OPEN_ROUTE, PrismEdgeOverlayService.ROUTE_HOME)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        }
        if (launch != null) startActivity(launch)
        finish()
    }
}
