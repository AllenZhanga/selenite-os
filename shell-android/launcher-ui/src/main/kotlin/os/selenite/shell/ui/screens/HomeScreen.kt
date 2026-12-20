package os.selenite.shell.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import os.selenite.core.memory.CrystalActionChip
import os.selenite.core.memory.CrystalMicroApp
import os.selenite.core.memory.SelenitePersistedState
import os.selenite.core.safety.AuditStatus
import os.selenite.shell.ui.components.CrystalMicroAppCard
import os.selenite.shell.ui.theme.LocalSeleniteZoneColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun HomeScreen(
    state: SelenitePersistedState,
    isBusy: Boolean,
    assistantReply: String?,
    onToggleFocus: () -> Unit,
    onOpenAudit: () -> Unit,
    onSimulateNoise: () -> Unit,
    onSimulateUrgent: () -> Unit,
    onSimulateRedOtp: () -> Unit,
    onCopyPickup: (String) -> Unit,
    onTogglePickup: (String) -> Unit,
    onDismissUrgent: (String) -> Unit,
    onSpawnTemplate: (String) -> Unit,
    onUpdateMicroApp: (CrystalMicroApp) -> Unit,
    onArchiveMicroApp: (String) -> Unit,
    onActionChip: (CrystalActionChip) -> Unit,
    onSubmitCommand: (String) -> Unit,
    onDismissReply: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var alchemyExpanded by remember { mutableStateOf(false) }
    var commandText by remember { mutableStateOf("") }
    val zc = LocalSeleniteZoneColors.current
    val dateLabel = remember {
        SimpleDateFormat("M月d日 EEEE", Locale.SIMPLIFIED_CHINESE).format(Date())
    }
    val blockedCount = state.auditLogs.count {
        it.status == AuditStatus.BLOCKED || it.status == AuditStatus.RED_BYPASS
    }
    val snap = state.alchemySnapshot

    Column(modifier = modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Header: Date + Focus Shield + Audit Badge
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = dateLabel,
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = if (state.focusMode) "✦ 晶体结界已开启 · 仅放行紧急与红区" else "月光水晶活桌面 · 轻盈无打扰",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = if (state.focusMode) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, if (state.focusMode) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline),
                            modifier = Modifier.clickable { onToggleFocus() },
                        ) {
                            Text(
                                text = if (state.focusMode) "✦ 结界中" else "◇ 日常态",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (state.focusMode) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            modifier = Modifier.clickable { onOpenAudit() },
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Shield,
                                    contentDescription = "审计日志",
                                    modifier = Modifier.size(15.dp),
                                    tint = MaterialTheme.colorScheme.primary,
                                )
                                Text(
                                    text = blockedCount.toString(),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                        }
                    }
                }
            }

            // Assistant reply banner (if any)
            if (!assistantReply.isNullOrBlank()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = zc.crystalSurface,
                        border = BorderStroke(1.dp, zc.crystalBorder),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text("◇ 意图路由回执", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
                                Text(
                                    text = "关闭",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.clickable { onDismissReply() },
                                )
                            }
                            Text(assistantReply, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }

            // Urgent Pass-through Items
            items(snap.urgentItems, key = { it.id }) { urgent ->
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = zc.yellowBg,
                    border = BorderStroke(1.dp, zc.yellowBorder),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(13.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "⚡ 紧急穿透 · ${urgent.title}",
                                style = MaterialTheme.typography.labelLarge,
                                color = zc.yellowFg,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                text = "知道了",
                                style = MaterialTheme.typography.labelSmall,
                                color = zc.yellowFg,
                                modifier = Modifier.clickable { onDismissUrgent(urgent.id) },
                            )
                        }
                        Text(urgent.summary, style = MaterialTheme.typography.bodySmall, color = zc.yellowFg)
                    }
                }
            }

            // Notification Alchemy Capsule Card
            item {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { alchemyExpanded = !alchemyExpanded }
                                .padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Top,
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = zc.crystalSurface,
                                        border = BorderStroke(1.dp, zc.crystalBorder),
                                    ) {
                                        Text(
                                            text = "✦ 通知炼金",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                        )
                                    }
                                    Text(
                                        text = "已吸收 ${snap.totalAbsorbedNoise} 条噪音",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Text(
                                    text = "唯一值得看：${snap.latestHighlight}",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Text(
                                text = if (alchemyExpanded) "收起" else "展开",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(start = 8.dp),
                            )
                        }

                        AnimatedVisibility(visible = alchemyExpanded) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 14.dp, end = 14.dp, bottom = 14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    NoiseBucketTile("群聊刷屏", snap.chatFloodCount, Modifier.weight(1f))
                                    NoiseBucketTile("电商促销", snap.promoCount, Modifier.weight(1f))
                                    NoiseBucketTile("资讯推送", snap.newsCount, Modifier.weight(1f))
                                }
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = zc.redBg,
                                    border = BorderStroke(1.dp, zc.redBorder),
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 10.dp, vertical = 8.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Text(
                                            text = "红区直通（银行/OTP，AI 零读取）",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = zc.redFg,
                                        )
                                        Text(
                                            text = "${snap.redBypassCount} 条",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = zc.redFg,
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                    }
                                }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    SimPill("模拟噪音 +2", zc.greenBg, zc.greenFg, zc.greenBorder, onSimulateNoise)
                                    SimPill("模拟外卖穿透", zc.yellowBg, zc.yellowFg, zc.yellowBorder, onSimulateUrgent)
                                    SimPill("模拟招行验证码", zc.redBg, zc.redFg, zc.redBorder, onSimulateRedOtp)
                                }
                            }
                        }
                    }
                }
            }

            // Pickup code card (if any)
            items(snap.pickupCodes.take(2), key = { it.id }) { pickup ->
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(3.dp), modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Surface(shape = RoundedCornerShape(6.dp), color = zc.greenBg) {
                                    Text(
                                        text = "取件码",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = zc.greenFg,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                    )
                                }
                                Text(pickup.station, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Text(
                                text = "${pickup.courier} ${pickup.code}",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                textDecoration = if (pickup.picked) TextDecoration.LineThrough else TextDecoration.None,
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier.clickable { onCopyPickup(pickup.code) },
                            ) {
                                Text("复制", style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp))
                            }
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (pickup.picked) MaterialTheme.colorScheme.surfaceVariant else zc.crystalSurface,
                                border = BorderStroke(1.dp, if (pickup.picked) MaterialTheme.colorScheme.outline else zc.crystalBorder),
                                modifier = Modifier.clickable { onTogglePickup(pickup.id) },
                            ) {
                                Text(
                                    text = if (pickup.picked) "恢复" else "已取",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (pickup.picked) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                )
                            }
                        }
                    }
                }
            }

            // Ephemeral Micro-Apps header
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "阅后即焚 · 晶体微应用 (${state.activeMicroApps.size})",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = "零广告 · 本地渲染",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            if (state.activeMicroApps.isEmpty()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text("桌面很纯净", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Medium)
                            Text(
                                "点下方快捷芯片造一个微应用，或去光棱池把跨 App 碎片结晶到桌面。",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            } else {
                items(state.activeMicroApps, key = { it.id }) { app ->
                    CrystalMicroAppCard(
                        app = app,
                        onUpdate = onUpdateMicroApp,
                        onArchive = onArchiveMicroApp,
                        onActionChip = onActionChip,
                    )
                }
            }

            // Spawn quick chips
            item {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "+ 对话造一个微应用",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        SpawnChip("🍜 AA 分账") { onSpawnTemplate("aa") }
                        SpawnChip("⏱ 番茄钟") { onSpawnTemplate("pomodoro") }
                        SpawnChip("💧 饮水打卡") { onSpawnTemplate("water") }
                        SpawnChip("✈️ 东京行程") { onSpawnTemplate("trip") }
                    }
                }
                Spacer(Modifier.height(6.dp))
            }
        }

        // Bottom Selenite Command Bar
        Surface(
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    QuickCmdChip("导航去虹桥") { onSubmitCommand("导航去虹桥火车站") }
                    QuickCmdChip("发微信消息") { onSubmitCommand("给张三发微信说晚到10分钟") }
                    QuickCmdChip("查银行余额") { onSubmitCommand("打开招商银行查余额") }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedTextField(
                        value = commandText,
                        onValueChange = { commandText = it },
                        placeholder = { Text("输入指令、Intent 或微应用需求…", style = MaterialTheme.typography.bodySmall) },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(16.dp),
                    )
                    if (isBusy) {
                        CircularProgressIndicator(modifier = Modifier.size(28.dp), strokeWidth = 2.5.dp)
                    } else {
                        IconButton(
                            onClick = {
                                val cmd = commandText
                                commandText = ""
                                onSubmitCommand(cmd)
                            },
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Send,
                                contentDescription = "发送",
                                tint = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun NoiseBucketTile(label: String, count: Int, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
    ) {
        Column(
            modifier = Modifier.padding(vertical = 8.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(count.toString(), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun SimPill(
    label: String,
    bg: androidx.compose.ui.graphics.Color,
    fg: androidx.compose.ui.graphics.Color,
    border: androidx.compose.ui.graphics.Color,
    onClick: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = bg,
        border = BorderStroke(1.dp, border),
        modifier = Modifier.clickable(onClick = onClick),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = fg,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
        )
    }
}

@Composable
private fun SpawnChip(label: String, onClick: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier.clickable(onClick = onClick),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
        )
    }
}

@Composable
private fun QuickCmdChip(label: String, onClick: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        modifier = Modifier.clickable(onClick = onClick),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
        )
    }
}
