package os.selenite.shell.ui.screens

import android.app.role.RoleManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import os.selenite.core.ai.ByomConfig
import os.selenite.core.ai.ConnectionCheckResult
import os.selenite.core.driver.OsDriver
import os.selenite.core.driver.ShellRunMode
import os.selenite.core.memory.SelenitePersistedState
import os.selenite.core.memory.ThemeMode
import os.selenite.core.safety.AuditStatus
import os.selenite.core.safety.PolicyGuard
import os.selenite.core.safety.SafetyZone
import os.selenite.core.safety.ZoneClassifier
import os.selenite.shell.ui.theme.LocalSeleniteZoneColors
import os.selenite.shell.ui.theme.zoneStyle
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun SettingsScreen(
    state: SelenitePersistedState,
    byomConfig: ByomConfig,
    connectionCheck: ConnectionCheckResult?,
    isBusy: Boolean,
    osDriver: OsDriver,
    zoneClassifier: ZoneClassifier,
    permissionCheckTick: Int = 0,
    initialSubTab: Int = 0,
    onSetRunMode: (ShellRunMode) -> Unit,
    onSetThemeMode: (ThemeMode) -> Unit,
    onSetAutoClean: (Boolean) -> Unit,
    onSetEdgeOverlay: (Boolean) -> Unit,
    onSaveByom: (ByomConfig) -> Unit,
    onTestByom: (ByomConfig) -> Unit,
    onSetZoneOverride: (String, SafetyZone) -> Unit,
    onRestoreArchived: (String) -> Unit,
    onDeleteArchived: (String) -> Unit,
    onClearAudit: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var subTab by remember(initialSubTab) { mutableIntStateOf(initialSubTab) }
    val ctx = LocalContext.current
    val zc = LocalSeleniteZoneColors.current

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            text = "伴侣模式 · BYOM · 安全审计",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.SemiBold,
        )

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SubTabChip("模式与权限", subTab == 0, Modifier.weight(1f)) { subTab = 0 }
            SubTabChip("BYOM 模型", subTab == 1, Modifier.weight(1f)) { subTab = 1 }
            SubTabChip("审计与归档", subTab == 2, Modifier.weight(1f)) { subTab = 2 }
        }

        when (subTab) {
            0 -> ModeAndPermissionsSection(
                state = state,
                osDriver = osDriver,
                permissionCheckTick = permissionCheckTick,
                ctx = ctx,
                onSetRunMode = onSetRunMode,
                onSetThemeMode = onSetThemeMode,
                onSetAutoClean = onSetAutoClean,
                onSetEdgeOverlay = onSetEdgeOverlay,
            )

            1 -> ByomConfigSection(
                current = byomConfig,
                connectionCheck = connectionCheck,
                isBusy = isBusy,
                onSave = onSaveByom,
                onTest = onTestByom,
            )

            2 -> AuditAndMemorySection(
                state = state,
                zoneClassifier = zoneClassifier,
                zc = zc,
                onSetZoneOverride = onSetZoneOverride,
                onRestoreArchived = onRestoreArchived,
                onDeleteArchived = onDeleteArchived,
                onClearAudit = onClearAudit,
            )
        }
    }
}

@Composable
private fun ModeAndPermissionsSection(
    state: SelenitePersistedState,
    osDriver: OsDriver,
    permissionCheckTick: Int,
    ctx: Context,
    onSetRunMode: (ShellRunMode) -> Unit,
    onSetThemeMode: (ThemeMode) -> Unit,
    onSetAutoClean: (Boolean) -> Unit,
    onSetEdgeOverlay: (Boolean) -> Unit,
) {
    val notifOk = remember(permissionCheckTick) { osDriver.hasNotificationAccess() }
    val overlayOk = remember(permissionCheckTick) { osDriver.hasOverlayPermission() }
    val homeOk = remember(permissionCheckTick) { osDriver.isDefaultHomeLauncher() }

    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(bottom = 16.dp)) {
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("运行模式（适配一加 & 小米双真机）", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        SubTabChip("完整桌面（推荐一加）", state.runMode == ShellRunMode.FULL_LAUNCHER, Modifier.weight(1f)) {
                            onSetRunMode(ShellRunMode.FULL_LAUNCHER)
                        }
                        SubTabChip("伴侣模式（推荐小米）", state.runMode == ShellRunMode.COMPANION_CAPSULE, Modifier.weight(1f)) {
                            onSetRunMode(ShellRunMode.COMPANION_CAPSULE)
                        }
                    }
                    Text(
                        text = if (state.runMode == ShellRunMode.FULL_LAUNCHER)
                            "接管系统主桌面（ROLE_HOME），适合一加 ColorOS / Pixel / 原生 AOSP。"
                        else
                            "保留原厂桌面与全面屏手势，仅使用「Selenite Now 小组件 + 侧边光棱胶囊 + 通知炼金」。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("外观主题", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        SubTabChip("跟随系统", state.themeMode == ThemeMode.SYSTEM, Modifier.weight(1f)) { onSetThemeMode(ThemeMode.SYSTEM) }
                        SubTabChip("月光浅色", state.themeMode == ThemeMode.LIGHT, Modifier.weight(1f)) { onSetThemeMode(ThemeMode.LIGHT) }
                        SubTabChip("暗夜模式", state.themeMode == ThemeMode.DARK, Modifier.weight(1f)) { onSetThemeMode(ThemeMode.DARK) }
                    }
                }
            }
        }

        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("系统权限向导（全部官方合规接口）", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    PermissionRow("通知炼金访问权", if (notifOk) "已授权" else "未授权", notifOk) {
                        runCatching { ctx.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) }
                    }
                    PermissionRow("默认主桌面 (ROLE_HOME)", if (homeOk) "已接管" else "未接管", homeOk) {
                        runCatching {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                                val rm = ctx.getSystemService(RoleManager::class.java)
                                if (rm?.isRoleAvailable(RoleManager.ROLE_HOME) == true) {
                                    ctx.startActivity(rm.createRequestRoleIntent(RoleManager.ROLE_HOME))
                                } else {
                                    ctx.startActivity(Intent(Settings.ACTION_HOME_SETTINGS))
                                }
                            } else {
                                ctx.startActivity(Intent(Settings.ACTION_HOME_SETTINGS))
                            }
                        }
                    }
                    PermissionRow("侧边光棱悬浮窗", if (overlayOk) "已授权" else "未授权", overlayOk) {
                        runCatching {
                            ctx.startActivity(
                                Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${ctx.packageName}")),
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("启用侧边光棱悬浮胶囊", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
                            Text("需悬浮窗权限；小米伴侣模式强烈推荐", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(checked = state.edgeOverlayEnabled, onCheckedChange = onSetEdgeOverlay)
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("结界中自动清除低优通知", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
                            Text("仅清除已归类噪音，绝不触碰红区/紧急", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(checked = state.autoCleanAbsorbedInFocus, onCheckedChange = onSetAutoClean)
                    }
                }
            }
        }
    }
}

@Composable
private fun PermissionRow(title: String, status: String, ok: Boolean, onOpen: () -> Unit) {
    val zc = LocalSeleniteZoneColors.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
            Text(status, style = MaterialTheme.typography.labelSmall, color = if (ok) zc.greenFg else MaterialTheme.colorScheme.onSurfaceVariant)
        }
        OutlinedButton(onClick = onOpen) {
            Text(if (ok) "管理" else "去授权", style = MaterialTheme.typography.labelSmall)
        }
    }
}

@Composable
private fun ByomConfigSection(
    current: ByomConfig,
    connectionCheck: ConnectionCheckResult?,
    isBusy: Boolean,
    onSave: (ByomConfig) -> Unit,
    onTest: (ByomConfig) -> Unit,
) {
    var providerId by remember(current.providerId) { mutableStateOf(current.providerId) }
    var displayName by remember(current.displayName) { mutableStateOf(current.displayName) }
    var baseUrl by remember(current.baseUrl) { mutableStateOf(current.baseUrl) }
    var model by remember(current.model) { mutableStateOf(current.model) }
    var apiKey by remember(current.apiKey) { mutableStateOf(current.apiKey) }
    val zc = LocalSeleniteZoneColors.current

    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(bottom = 16.dp)) {
        item {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = zc.greenBg,
                border = BorderStroke(1.dp, zc.greenBorder),
            ) {
                Text(
                    text = "🔒 API Key 仅通过 AndroidKeyStore AES-256-GCM 硬件加密存储在本机，无任何中转服务器。",
                    style = MaterialTheme.typography.labelSmall,
                    color = zc.greenFg,
                    modifier = Modifier.padding(12.dp),
                )
            }
        }
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ByomConfig.PRESETS.forEach { preset ->
                    SubTabChip(preset.displayName, providerId == preset.providerId) {
                        providerId = preset.providerId
                        displayName = preset.displayName
                        baseUrl = preset.baseUrl
                        model = preset.model
                    }
                }
            }
        }
        item {
            OutlinedTextField(
                value = baseUrl,
                onValueChange = { baseUrl = it },
                label = { Text("Base URL（OpenAI 兼容）") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        item {
            OutlinedTextField(
                value = model,
                onValueChange = { model = it },
                label = { Text("模型名称") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        item {
            OutlinedTextField(
                value = apiKey,
                onValueChange = { apiKey = it },
                label = { Text("API Key（本地 Ollama 可留空）") },
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                modifier = Modifier.fillMaxWidth(),
            )
        }
        item {
            val draft = ByomConfig(providerId, displayName, baseUrl.trim(), model.trim(), apiKey.trim())
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(onClick = { onSave(draft) }, modifier = Modifier.weight(1f)) {
                    Text("加密保存")
                }
                OutlinedButton(
                    onClick = { onTest(draft) },
                    enabled = !isBusy,
                    modifier = Modifier.weight(1f),
                ) {
                    Text(if (isBusy) "测试中…" else "测试连接")
                }
            }
        }
        if (connectionCheck != null) {
            item {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (connectionCheck.success) zc.greenBg else zc.redBg,
                    border = BorderStroke(1.dp, if (connectionCheck.success) zc.greenBorder else zc.redBorder),
                ) {
                    Text(
                        text = connectionCheck.message + if (connectionCheck.modelReply.isNotBlank()) " · 回复: ${connectionCheck.modelReply}" else "",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (connectionCheck.success) zc.greenFg else zc.redFg,
                        modifier = Modifier.padding(12.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun AuditAndMemorySection(
    state: SelenitePersistedState,
    zoneClassifier: ZoneClassifier,
    zc: os.selenite.shell.ui.theme.SeleniteZoneColors,
    onSetZoneOverride: (String, SafetyZone) -> Unit,
    onRestoreArchived: (String) -> Unit,
    onDeleteArchived: (String) -> Unit,
    onClearAudit: () -> Unit,
) {
    val timeFmt = remember { SimpleDateFormat("HH:mm:ss", Locale.getDefault()) }

    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(bottom = 16.dp)) {
        // Archived Micro-Apps
        item {
            Text(
                text = "已结晶归档（${state.archivedCrystals.size}）",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
            )
        }
        if (state.archivedCrystals.isEmpty()) {
            item {
                Text(
                    "暂无归档微应用。在活桌面点击卡片右上角「结晶归档」后会自动保存于此。",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            items(state.archivedCrystals, key = { it.id }) { arch ->
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = zc.crystalSurface,
                    border = BorderStroke(1.dp, zc.crystalBorder),
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(arch.title, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                        Text(arch.summaryMarkdown, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("恢复到桌面", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, modifier = Modifier.clickable { onRestoreArchived(arch.id) })
                            Text("永久删除", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error, modifier = Modifier.clickable { onDeleteArchived(arch.id) })
                        }
                    }
                }
            }
        }

        // Key Safety Zone Quick Overrides
        item {
            Text(
                text = "核心应用分区规则（红区已锁定 🔒）",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(top = 8.dp),
            )
        }
        val previewPkgs = listOf("cmb.pb" to "招商银行", "com.eg.android.alipaygphone" to "支付宝", "com.tencent.mm" to "微信", "com.sankuai.meituan" to "美团", "com.autonavi.minimap" to "高德地图")
        items(previewPkgs, key = { it.first }) { (pkg, label) ->
            val rule = zoneClassifier.classify(pkg, label)
            val (bg, fg, border) = zoneStyle(rule.zone)
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(label + if (rule.locked) " 🔒" else "", style = MaterialTheme.typography.bodySmall)
                    if (rule.locked) {
                        Surface(shape = RoundedCornerShape(8.dp), color = bg, border = BorderStroke(1.dp, border)) {
                            Text("红区锁定", style = MaterialTheme.typography.labelSmall, color = fg, modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp))
                        }
                    } else {
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            listOf(SafetyZone.GREEN, SafetyZone.YELLOW, SafetyZone.RED).forEach { z ->
                                val (zb, zf, zbd) = zoneStyle(z)
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = if (rule.zone == z) zb else MaterialTheme.colorScheme.surfaceVariant,
                                    border = if (rule.zone == z) BorderStroke(1.dp, zbd) else null,
                                    modifier = Modifier.clickable { onSetZoneOverride(pkg, z) },
                                ) {
                                    Text(
                                        PolicyGuard.zoneZh(z).first().toString(),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (rule.zone == z) zf else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Audit Logs
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("本地行为审计日志 (${state.auditLogs.size})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Text(
                    "一键清空",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.clickable { onClearAudit() },
                )
            }
        }

        items(state.auditLogs, key = { it.id }) { event ->
            val (bg, fg, border) = when (event.status) {
                AuditStatus.BLOCKED, AuditStatus.RED_BYPASS -> Triple(zc.redBg, zc.redFg, zc.redBorder)
                AuditStatus.CONFIRM, AuditStatus.PASSTHROUGH, AuditStatus.SHARD -> Triple(zc.yellowBg, zc.yellowFg, zc.yellowBorder)
                AuditStatus.CRYSTALLIZED -> Triple(zc.crystalSurface, MaterialTheme.colorScheme.primary, zc.crystalBorder)
                AuditStatus.ALLOWED, AuditStatus.ABSORBED -> Triple(zc.greenBg, zc.greenFg, zc.greenBorder)
            }
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Surface(shape = RoundedCornerShape(6.dp), color = bg, border = BorderStroke(1.dp, border)) {
                            Text(event.status.name, style = MaterialTheme.typography.labelSmall, color = fg, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                        }
                        Spacer(Modifier.width(6.dp))
                        Text(timeFmt.format(Date(event.timestampMillis)), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text(event.detail, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}

@Composable
private fun SubTabChip(
    label: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Surface(
        modifier = modifier.clickable(onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )
        }
    }
}
