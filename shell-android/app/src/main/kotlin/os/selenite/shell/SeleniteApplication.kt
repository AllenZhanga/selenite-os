package os.selenite.shell

import android.app.Application
import os.selenite.shell.driver.SeleniteRuntimeHub
import os.selenite.shell.overlay.SeleniteNowWidgetProvider

class SeleniteApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        val hub = SeleniteRuntimeHub.getInstance(this)
        hub.setWidgetRefreshCallback {
            SeleniteNowWidgetProvider.refreshAll(this)
        }
    }
}
