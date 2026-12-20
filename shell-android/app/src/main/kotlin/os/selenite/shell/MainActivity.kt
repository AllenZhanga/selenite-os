package os.selenite.shell

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import os.selenite.shell.overlay.PrismEdgeOverlayService
import os.selenite.shell.ui.SeleniteRootScreen
import os.selenite.shell.ui.SeleniteViewModel
import os.selenite.shell.ui.theme.SeleniteTheme

class MainActivity : ComponentActivity() {

    private val viewModel: SeleniteViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        viewModel.openRouteFromIntent(intent?.getStringExtra(PrismEdgeOverlayService.EXTRA_OPEN_ROUTE))
        setContent {
            val state by viewModel.state.collectAsStateWithLifecycle()
            SeleniteTheme(themeMode = state.themeMode) {
                SeleniteRootScreen(viewModel = viewModel)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        viewModel.openRouteFromIntent(intent.getStringExtra(PrismEdgeOverlayService.EXTRA_OPEN_ROUTE))
    }

    override fun onResume() {
        super.onResume()
        viewModel.refreshInstalledApps()
    }
}
