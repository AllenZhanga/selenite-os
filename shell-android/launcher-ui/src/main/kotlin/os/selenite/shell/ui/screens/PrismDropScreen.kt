package os.selenite.shell.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import os.selenite.core.ai.ByomConfig
import os.selenite.core.driver.PrismShard
import os.selenite.shell.ui.theme.LocalSeleniteZoneColors

@Composable
fun PrismDropScreen(
    shards: List<PrismShard>,
    byomConfig: ByomConfig,
    isBusy: Boolean,
    onCaptureClipboard: () -> Unit,
    onAddDemoShard: (pkg: String, label: String, contentType: String, text: String) -> Unit,
    onRemoveShard: (String) -> Unit,
    onCrystallize: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val zc = LocalSeleniteZoneColors.current

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "◇ 光棱剪切池 · Prism Drop",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = "在任何绿/黄区 App 里点「分享 → 收入 Selenite 光棱」或吸取剪贴板，零打字聚光成微应用。红区 App 自动禁收。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        // Capture controls
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    OutlinedButton(
                        onClick = onCaptureClipboard,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("从当前剪贴板吸入晶粒")
                    }
                    Text(
                        text = "快速体验（模拟跨 App 丢入碎片）",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        DemoShardBtn("+ 航班", zc.greenBg, zc.greenFg, zc.greenBorder, Modifier.weight(1f)) {
                            onAddDemoShard("com.umetrip.android", "航旅纵横", "航班票务", "NH972 12/24 08:30 上海浦东 → 东京羽田 T3")
                        }
                        DemoShardBtn("+ 美食", zc.yellowBg, zc.yellowFg, zc.yellowBorder, Modifier.weight(1f)) {
                            onAddDemoShard("com.xingin.xhs", "小红书", "美食攻略", "涉谷 Blue Bottle 早咖啡，新宿 AFURI 拉面 ¥1400 日元")
                        }
                    }
                    DemoShardBtn("⛔ 测试红区拦截（模拟招商银行）", zc.redBg, zc.redFg, zc.redBorder, Modifier.fillMaxWidth()) {
                        onAddDemoShard("cmb.pb", "招商银行", "余额信息", "活期余额 ¥88,888")
                    }
                }
            }
        }

        // Current Shard Pool
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "已聚光碎片 (${shards.size})",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = if (byomConfig.isConfigured) "引擎：${byomConfig.displayName}" else "引擎：本地离线",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }

        if (shards.isEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                ) {
                    Text(
                        text = "光棱池为空。点上方「+ 航班 / + 美食」或在其他 App 分享内容给 Selenite 即可吸入晶粒。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(18.dp),
                    )
                }
            }
        } else {
            items(shards, key = { it.id }) { shard ->
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = zc.crystalSurface,
                    border = BorderStroke(1.dp, zc.crystalBorder),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top,
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(
                                text = "${shard.sourceLabel} · ${shard.contentLabel}",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            Text(shard.text, style = MaterialTheme.typography.bodySmall)
                        }
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "移除",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.clickable { onRemoveShard(shard.id) },
                        )
                    }
                }
            }
        }

        // Primary Crystallize Button
        item {
            Button(
                onClick = onCrystallize,
                enabled = shards.isNotEmpty() && !isBusy,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
            ) {
                if (isBusy) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary,
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("正在折射结晶…")
                } else {
                    Text("✦ 折射结晶为微应用并钉到活桌面")
                }
            }
        }
    }
}

@Composable
private fun DemoShardBtn(
    text: String,
    bg: androidx.compose.ui.graphics.Color,
    fg: androidx.compose.ui.graphics.Color,
    border: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Surface(
        modifier = modifier.clickable(onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        color = bg,
        border = BorderStroke(1.dp, border),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            color = fg,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
        )
    }
}
