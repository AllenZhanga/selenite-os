package os.selenite.shell.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import os.selenite.core.memory.CrystalActionChip
import os.selenite.core.memory.CrystalBlock
import os.selenite.core.memory.CrystalMicroApp
import os.selenite.shell.ui.theme.LocalSeleniteZoneColors

/**
 * Native Jetpack Compose renderer for declarative `selenite.microapp.v1` cards.
 * Zero WebView overhead, zero arbitrary code execution, instant local interactivity.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CrystalMicroAppCard(
    app: CrystalMicroApp,
    onUpdate: (CrystalMicroApp) -> Unit,
    onArchive: (String) -> Unit,
    onActionChip: (CrystalActionChip) -> Unit,
    modifier: Modifier = Modifier,
) {
    val zc = LocalSeleniteZoneColors.current

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = zc.crystalSurface,
        border = BorderStroke(1.dp, zc.crystalBorder),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = app.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = app.origin,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(Modifier.width(8.dp))
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.clickable { onArchive(app.id) },
                ) {
                    Text(
                        text = "结晶归档",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                    )
                }
            }

            app.blocks.forEach { block ->
                when (block) {
                    is CrystalBlock.CurrencyConverterBlock -> CurrencyConverterSection(block) { updated ->
                        onUpdate(app.copy(blocks = app.blocks.map { if (it.id == block.id) updated else it }))
                    }

                    is CrystalBlock.ChecklistBlock -> ChecklistSection(block) { updated ->
                        onUpdate(app.copy(blocks = app.blocks.map { if (it.id == block.id) updated else it }))
                    }

                    is CrystalBlock.BillSplitBlock -> BillSplitSection(block) { updated ->
                        onUpdate(app.copy(blocks = app.blocks.map { if (it.id == block.id) updated else it }))
                    }

                    is CrystalBlock.CountdownTimerBlock -> CountdownSection(block) { updated ->
                        onUpdate(app.copy(blocks = app.blocks.map { if (it.id == block.id) updated else it }))
                    }

                    is CrystalBlock.ProgressCounterBlock -> ProgressCounterSection(block) { updated ->
                        onUpdate(app.copy(blocks = app.blocks.map { if (it.id == block.id) updated else it }))
                    }

                    is CrystalBlock.BudgetBarBlock -> BudgetBarSection(block)

                    is CrystalBlock.KeyValueBlock -> KeyValueSection(block)

                    is CrystalBlock.IntentActionRowBlock -> {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            block.actions.forEach { chip ->
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(1.dp, zc.crystalBorder),
                                    modifier = Modifier.clickable { onActionChip(chip) },
                                ) {
                                    Text(
                                        text = "↗ ${chip.label}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CurrencyConverterSection(
    block: CrystalBlock.CurrencyConverterBlock,
    onChange: (CrystalBlock.CurrencyConverterBlock) -> Unit,
) {
    var inputText by remember(block.id) { mutableStateOf(if (block.amount % 1.0 == 0.0) block.amount.toLong().toString() else block.amount.toString()) }
    val converted = block.amount * block.rate

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                Text(
                    text = block.fromCurrency,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = FontWeight.Medium,
                )
                Spacer(Modifier.width(8.dp))
                OutlinedTextField(
                    value = inputText,
                    onValueChange = { raw ->
                        inputText = raw.filter { it.isDigit() || it == '.' }
                        onChange(block.copy(amount = inputText.toDoubleOrNull() ?: 0.0))
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.width(108.dp),
                    textStyle = MaterialTheme.typography.bodySmall,
                )
            }
            Text(
                text = "≈ ¥${"%.1f".format(converted)}",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary,
            )
        }
    }
}

@Composable
private fun ChecklistSection(
    block: CrystalBlock.ChecklistBlock,
    onChange: (CrystalBlock.ChecklistBlock) -> Unit,
) {
    val done = block.items.count { it.done }
    val total = block.items.size.coerceAtLeast(1)
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(block.heading, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("$done/${block.items.size}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        LinearProgressIndicator(
            progress = { done.toFloat() / total.toFloat() },
            gapSize = 0.dp,
            drawStopIndicator = {},
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(3.dp)),
        )
        Spacer(Modifier.height(2.dp))
        block.items.forEach { item ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        onChange(
                            block.copy(
                                items = block.items.map {
                                    if (it.id == item.id) it.copy(done = !it.done) else it
                                },
                            ),
                        )
                    },
            ) {
                Checkbox(
                    checked = item.done,
                    onCheckedChange = { checked ->
                        onChange(
                            block.copy(
                                items = block.items.map {
                                    if (it.id == item.id) it.copy(done = checked) else it
                                },
                            ),
                        )
                    },
                )
                Text(
                    text = item.label,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (item.done) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                    textDecoration = if (item.done) TextDecoration.LineThrough else TextDecoration.None,
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BillSplitSection(
    block: CrystalBlock.BillSplitBlock,
    onChange: (CrystalBlock.BillSplitBlock) -> Unit,
) {
    var totalText by remember(block.id) { mutableStateOf(block.totalAmount.toInt().toString()) }
    var peopleText by remember(block.id) { mutableStateOf(block.peopleCount.toString()) }
    val zc = LocalSeleniteZoneColors.current

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedTextField(
                value = totalText,
                onValueChange = { raw ->
                    totalText = raw.filter { it.isDigit() || it == '.' }
                    onChange(block.copy(totalAmount = totalText.toDoubleOrNull() ?: 0.0))
                },
                label = { Text("总金额(¥)") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.weight(1f),
            )
            OutlinedTextField(
                value = peopleText,
                onValueChange = { raw ->
                    peopleText = raw.filter { it.isDigit() }
                    val n = (peopleText.toIntOrNull() ?: 1).coerceIn(1, 16)
                    val flags = (0 until n).map { idx -> block.paidFlags.getOrElse(idx) { false } }
                    onChange(block.copy(peopleCount = n, paidFlags = flags))
                },
                label = { Text("人数") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.width(88.dp),
            )
        }
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("人均应付", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(
                    "¥${"%.1f".format(block.perPerson())}",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            block.paidFlags.forEachIndexed { idx, paid ->
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (paid) zc.greenBg else MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, if (paid) zc.greenBorder else MaterialTheme.colorScheme.outline),
                    modifier = Modifier.clickable {
                        val updated = block.paidFlags.toMutableList().apply { this[idx] = !paid }
                        onChange(block.copy(paidFlags = updated))
                    },
                ) {
                    Text(
                        text = "${if (paid) "✓" else "○"} 成员${idx + 1}",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (paid) zc.greenFg else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun CountdownSection(
    block: CrystalBlock.CountdownTimerBlock,
    onChange: (CrystalBlock.CountdownTimerBlock) -> Unit,
) {
    val mm = "%02d".format(block.remainingSeconds / 60)
    val ss = "%02d".format(block.remainingSeconds % 60)
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
        Text(
            text = "$mm:$ss",
            style = MaterialTheme.typography.displaySmall,
            fontWeight = FontWeight.SemiBold,
        )
        Text(
            text = if (block.running) "✦ 深潜专注中" else block.label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            Button(
                onClick = { onChange(block.copy(running = !block.running)) },
                modifier = Modifier.weight(1f),
            ) {
                Text(if (block.running) "暂停" else "开始计时")
            }
            OutlinedButton(
                onClick = { onChange(block.copy(running = false, remainingSeconds = block.durationSeconds)) },
                modifier = Modifier.weight(1f),
            ) {
                Text("重置")
            }
        }
    }
}

@Composable
private fun ProgressCounterSection(
    block: CrystalBlock.ProgressCounterBlock,
    onChange: (CrystalBlock.ProgressCounterBlock) -> Unit,
) {
    val pct = (block.current.toFloat() / block.goal.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(block.label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("${block.current} / ${block.goal} ${block.unit}", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
        }
        LinearProgressIndicator(
            progress = { pct },
            gapSize = 0.dp,
            drawStopIndicator = {},
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(3.dp)),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            Button(
                onClick = { onChange(block.copy(current = (block.current + 1).coerceAtMost(block.goal))) },
                modifier = Modifier.weight(1f),
            ) {
                Text("+1 ${block.unit}")
            }
            OutlinedButton(
                onClick = { onChange(block.copy(current = (block.current - 1).coerceAtLeast(0))) },
                modifier = Modifier.weight(1f),
            ) {
                Text("-1 ${block.unit}")
            }
        }
    }
}

@Composable
private fun BudgetBarSection(block: CrystalBlock.BudgetBarBlock) {
    val pct = (block.spent / block.total.coerceAtLeast(1.0)).toFloat().coerceIn(0f, 1f)
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(block.label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
                "${block.currencySymbol}${"%.0f".format(block.spent)} / ${block.currencySymbol}${"%.0f".format(block.total)}",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Medium,
            )
        }
        LinearProgressIndicator(
            progress = { pct },
            gapSize = 0.dp,
            drawStopIndicator = {},
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(3.dp)),
        )
    }
}

@Composable
private fun KeyValueSection(block: CrystalBlock.KeyValueBlock) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(block.heading, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.surface)
                .padding(10.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                block.entries.forEach { entry ->
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = entry.key,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.width(64.dp),
                        )
                        Text(
                            text = entry.value,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }
    }
}
