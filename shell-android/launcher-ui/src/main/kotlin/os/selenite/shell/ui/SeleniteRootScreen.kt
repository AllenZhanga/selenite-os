package os.selenite.shell.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Diamond
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import os.selenite.shell.ui.screens.AppDrawerScreen
import os.selenite.shell.ui.screens.HomeScreen
import os.selenite.shell.ui.screens.PrismDropScreen
import os.selenite.shell.ui.screens.SettingsScreen
import os.selenite.shell.ui.theme.LocalSeleniteZoneColors

@Composable
fun SeleniteRootScreen(viewModel: SeleniteViewModel) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val byomConfig by viewModel.byomConfig.collectAsStateWithLifecycle()
    val selectedTab by viewModel.selectedTab.collectAsStateWithLifecycle()
    val installedApps by viewModel.installedApps.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()
    val pendingConfirm by viewModel.pendingConfirmation.collectAsStateWithLifecycle()
    val connCheck by viewModel.connectionCheck.collectAsStateWithLifecycle()
    val toast by viewModel.toast.collectAsStateWithLifecycle()
    val assistantReply by viewModel.assistantReply.collectAsStateWithLifecycle()
    val permissionCheckTick by viewModel.permissionCheckTick.collectAsStateWithLifecycle()

    var settingsInitialSubTab by remember { mutableIntStateOf(0) }
    val snackbarHostState = remember { SnackbarHostState() }
    val zc = LocalSeleniteZoneColors.current

    LaunchedEffect(toast) {
        val current = toast ?: return@LaunchedEffect
        snackbarHostState.currentSnackbarData?.dismiss()
        val result = snackbarHostState.showSnackbar(
            message = current.message,
            actionLabel = if (current.undoArchiveId != null) "撤销恢复" else null,
            duration = SnackbarDuration.Short,
        )
        if (result == SnackbarResult.ActionPerformed && current.undoArchiveId != null) {
            viewModel.restoreArchived(current.undoArchiveId)
        }
        viewModel.clearToast()
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                NavigationBarItem(
                    selected = selectedTab == ShellTab.HOME,
                    onClick = { viewModel.selectTab(ShellTab.HOME) },
                    icon = { Icon(Icons.Outlined.AutoAwesome, contentDescription = null) },
                    label = { Text("活桌面") },
                )
                NavigationBarItem(
                    selected = selectedTab == ShellTab.PRISM,
                    onClick = { viewModel.selectTab(ShellTab.PRISM) },
                    icon = { Icon(Icons.Outlined.Diamond, contentDescription = null) },
                    label = { Text(if (state.prismShards.isNotEmpty()) "光棱(${state.prismShards.size})" else "光棱池") },
                )
                NavigationBarItem(
                    selected = selectedTab == ShellTab.DRAWER,
                    onClick = { viewModel.selectTab(ShellTab.DRAWER) },
                    icon = { Icon(Icons.Outlined.Apps, contentDescription = null) },
                    label = { Text("应用") },
                )
                NavigationBarItem(
                    selected = selectedTab == ShellTab.SETTINGS,
                    onClick = {
                        settingsInitialSubTab = 0
                        viewModel.selectTab(ShellTab.SETTINGS)
                    },
                    icon = { Icon(Icons.Outlined.Security, contentDescription = null) },
                    label = { Text("设置") },
                )
            }
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            when (selectedTab) {
                ShellTab.HOME -> HomeScreen(
                    state = state,
                    isBusy = isBusy,
                    assistantReply = assistantReply,
                    onToggleFocus = viewModel::toggleFocusMode,
                    onOpenAudit = {
                        settingsInitialSubTab = 2
                        viewModel.selectTab(ShellTab.SETTINGS)
                    },
                    onSimulateNoise = viewModel::simulateNoiseBurst,
                    onSimulateUrgent = viewModel::simulateUrgentDelivery,
                    onSimulateRedOtp = viewModel::simulateRedOtpBypass,
                    onCopyPickup = viewModel::copyPickupCode,
                    onTogglePickup = viewModel::togglePickupPicked,
                    onDismissUrgent = viewModel::dismissUrgent,
                    onSpawnTemplate = viewModel::spawnTemplate,
                    onUpdateMicroApp = viewModel::updateMicroApp,
                    onArchiveMicroApp = viewModel::archiveMicroApp,
                    onActionChip = viewModel::handleCrystalActionChip,
                    onSubmitCommand = viewModel::submitCommand,
                    onDismissReply = viewModel::dismissAssistantReply,
                )

                ShellTab.PRISM -> PrismDropScreen(
                    shards = state.prismShards,
                    byomConfig = byomConfig,
                    isBusy = isBusy,
                    onCaptureClipboard = viewModel::captureClipboardToPrism,
                    onAddDemoShard = viewModel::addDemoShard,
                    onRemoveShard = viewModel::removeShard,
                    onCrystallize = viewModel::crystallizeShardsToHome,
                )

                ShellTab.DRAWER -> AppDrawerScreen(
                    installedApps = installedApps,
                    zoneClassifier = viewModel.hub.zoneClassifier,
                    zoneVersionKey = state.zoneOverrides,
                    onLaunchApp = viewModel::launchApp,
                )

                ShellTab.SETTINGS -> SettingsScreen(
                    state = state,
                    byomConfig = byomConfig,
                    connectionCheck = connCheck,
                    isBusy = isBusy,
                    osDriver = viewModel.hub.osDriver,
                    zoneClassifier = viewModel.hub.zoneClassifier,
                    permissionCheckTick = permissionCheckTick,
                    initialSubTab = settingsInitialSubTab,
                    onSetRunMode = viewModel::setRunMode,
                    onSetThemeMode = viewModel::setThemeMode,
                    onSetAutoClean = viewModel::setAutoCleanAbsorbed,
                    onSetEdgeOverlay = viewModel::setEdgeOverlayEnabled,
                    onSaveByom = viewModel::saveByomConfig,
                    onTestByom = viewModel::testByomConnection,
                    onSetZoneOverride = viewModel::setZoneOverride,
                    onRestoreArchived = viewModel::restoreArchived,
                    onDeleteArchived = viewModel::deleteArchived,
                    onClearAudit = viewModel::clearAuditLogs,
                )
            }

            if (selectedTab == ShellTab.HOME && state.prismShards.isNotEmpty()) {
                Surface(
                    shape = RoundedCornerShape(topStart = 16.dp, bottomStart = 16.dp),
                    color = zc.crystalSurface,
                    border = BorderStroke(1.dp, zc.crystalBorder),
                    shadowElevation = 2.dp,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(bottom = 148.dp)
                        .clickable { viewModel.selectTab(ShellTab.PRISM) },
                ) {
                    Row(
                        modifier = Modifier.padding(start = 10.dp, end = 8.dp, top = 7.dp, bottom = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text("◇", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                        Text(
                            state.prismShards.size.toString(),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }
        }
    }

    // Yellow-Zone Human-in-the-Loop Confirmation Gate
    pendingConfirm?.let { req ->
        AlertDialog(
            onDismissRequest = viewModel::cancelConfirmation,
            title = {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Surface(shape = RoundedCornerShape(8.dp), color = zc.yellowBg, border = BorderStroke(1.dp, zc.yellowBorder)) {
                        Text("🟡 黄区确认门", style = MaterialTheme.typography.labelSmall, color = zc.yellowFg, modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp))
                    }
                    Text(req.appName, style = MaterialTheme.typography.titleMedium)
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("动作：${req.actionTitle}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
                    Text("通道：${req.channelDescription}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = req.draftPreview,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(10.dp),
                        )
                    }
                    Text(
                        "SeleniteOS 不会替你静默发送或下单；点击确认后会携带草稿跳转前台，由你本人完成。",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            },
            confirmButton = {
                Button(onClick = viewModel::confirmYellowAction) {
                    Text("确认并跳转由我发送")
                }
            },
            dismissButton = {
                TextButton(onClick = viewModel::cancelConfirmation) {
                    Text("取消")
                }
            },
        )
    }
}
