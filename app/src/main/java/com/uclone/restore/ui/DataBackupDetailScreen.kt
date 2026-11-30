package com.uclone.restore.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Inbox
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.uclone.restore.model.BackupEntry
import com.uclone.restore.model.BackupKind
import com.uclone.restore.model.BackupRef
import com.uclone.restore.model.PassiveBackupStateKind
import com.uclone.restore.model.UCloneSettings
import com.uclone.restore.util.Formatters

@Composable
internal fun DataBackupDetailScreen(
    state: UiState,
    viewModel: UCloneViewModel,
    modifier: Modifier,
    packageName: String?,
    ref: BackupRef?,
    onBackToBackups: () -> Unit,
) {
    val entry = remember(packageName, ref, state.backups, state.apps, state.restoreBackups, state.cloneRollbackBackups) {
        browseBackups(state).firstOrNull { it.packageName == packageName && it.ref == ref }
    }
    val settings = state.settings
    val indexed = entry?.indexed
    val appName = state.apps.firstOrNull { it.packageName == packageName }?.label ?: packageName.orEmpty()
    var action by remember(packageName, ref) { mutableStateOf<BackupDetailAction?>(null) }
    var target by remember(packageName, ref) { mutableStateOf<Int?>(null) }
    val path = entry?.displayPath(settings.rootDir)

    Column(
        modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberCollapsingScrollState())
            .padding(
                start = UCloneSpacing.gutter, end = UCloneSpacing.gutter,
                top = LocalTopBarContentPadding.current, bottom = LocalBottomBarContentPadding.current,
            ),
        verticalArrangement = Arrangement.spacedBy(UCloneSpacing.cardGap),
    ) {
        if (entry == null) {
            ScreenLargeTitle("备份详情")
            EmptyState(
                icon = Icons.Default.Inbox,
                title = "备份已不存在",
                message = "返回列表查看当前可用的备份。",
                tone = StatusTone.NEUTRAL,
                actionLabel = "返回备份列表",
                onAction = onBackToBackups,
            )
            return@Column
        }
        ScreenLargeTitle(
            title = entry.title,
            subtitle = listOf(entry.typeLabel, appName, entry.packageName).distinct().joinToString(" · "),
        )
        SectionCard("备份信息") {
            InfoRow("来源标签", indexed?.sourceUserId?.let { "user$it" } ?: "未标记")
            InfoRow("实际采集", indexed?.capturedFromUserId?.let { "user$it" } ?: "未记录")
            InfoRow("生成时间", entry.createdAt?.let { Formatters.time(it) } ?: "未记录")
            InfoRow("大小", entry.sizeKb?.let { Formatters.kilobytes(it) } ?: "未记录")
            (indexed?.reason?.ifBlank { null } ?: entry.rollback?.reason?.ifBlank { null })?.let { InfoRow("说明", it) }
            InfoRow("备份 ID", entry.ref.id)
        }
        SectionCard("恢复目标") {
            val quickTarget = when {
                entry.hasMainRollbackShortcut || entry.snapshot != null -> settings.mainUserId
                entry.isLatestCloneRollback -> settings.cloneUserId
                else -> null
            }
            if (quickTarget != null) {
                ToolRow(
                    title = "恢复到 ${settings.userName(quickTarget)}",
                    description = when {
                        entry.isFixedMainReturnPoint -> "使用这份固定 MAIN 返回点覆盖主系统，不同步分身。"
                        entry.isLatestCloneRollback -> "把分身恢复到这份最新回滚，不覆盖主系统。"
                        else -> "用这份备份覆盖主系统，不同步分身。"
                    },
                    actionLabel = "恢复",
                    icon = Icons.Default.RestartAlt,
                    primary = true,
                    onClick = { action = BackupDetailAction.QUICK_RESTORE },
                    showDivider = indexed != null,
                )
            }
            if (indexed != null) {
                ToolRow(
                    title = "选择恢复目标",
                    description = "下一步选择要覆盖的用户，不预选任何一侧。",
                    actionLabel = "选择",
                    icon = Icons.Default.RestartAlt,
                    primary = quickTarget == null,
                    onClick = { target = null; action = BackupDetailAction.PICK_TARGET },
                    showDivider = false,
                )
            }
        }
        SectionCard("记录的数据范围") {
            Text(
                "当前备份清单未提供分项范围，不把当前设置当作这份备份的记录。",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        SectionCard("备份管理") {
            if (indexed != null) {
                ToolRow(
                    title = "编辑备份信息",
                    description = "修改备注或来源标签，不移动备份内容，也不改变实际采集用户。",
                    actionLabel = "编辑",
                    icon = Icons.Default.Edit,
                    onClick = { action = BackupDetailAction.EDIT },
                )
            }
            if (indexed != null || entry.snapshot != null || entry.hasMainRollbackShortcut) {
                ToolRow(
                    title = "删除这份备份",
                    description = indexed?.deleteBlockedReason ?: "只删除这一份，其他备份不受影响。",
                    actionLabel = "删除",
                    icon = Icons.Default.Delete,
                    danger = true,
                    enabled = indexed?.canDelete != false,
                    onClick = { action = BackupDetailAction.DELETE },
                    showDivider = false,
                )
            }
            Text("保存位置", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            SingleLinePathText(path.orEmpty())
        }
    }

    if (entry == null) return
    SheetHost(action) { step ->
        when (step) {
            BackupDetailAction.EDIT -> if (indexed != null) {
                EditIndexedBackupSheet(
                    backup = indexed,
                    settings = settings,
                    onDismiss = { action = null },
                    onSave = { name, sourceUserId ->
                        action = null
                        viewModel.updateBackupMetadata(indexed, name, sourceUserId)
                    },
                )
            }
            BackupDetailAction.PICK_TARGET -> UCloneAlertSheet(
                onDismissRequest = { action = null },
                title = { Text("选择恢复目标") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(entry.title)
                        TargetChoices(settings, target, onSelect = { target = it })
                    }
                },
                confirmButton = {
                    DialogActionButton("下一步", onClick = { action = BackupDetailAction.CONFIRM_TARGET }, primary = true, enabled = target != null)
                },
                dismissButton = { DialogActionButton("取消", onClick = { action = null }) },
            )
            BackupDetailAction.CONFIRM_TARGET, BackupDetailAction.QUICK_RESTORE -> {
                val chosen = if (step == BackupDetailAction.CONFIRM_TARGET) target else {
                    if (entry.isLatestCloneRollback) settings.cloneUserId else settings.mainUserId
                }
                if (chosen != null) {
                    BackupRestoreReview(
                        entry = entry,
                        target = settings.userName(chosen),
                        path = path.orEmpty(),
                        onDismiss = { action = null },
                        onConfirm = {
                            action = null
                            when {
                                step == BackupDetailAction.CONFIRM_TARGET && indexed != null ->
                                    viewModel.restoreSelectedBackup(entry.packageName, entry.ref.kind, entry.ref.id, chosen)
                                step != BackupDetailAction.QUICK_RESTORE -> Unit
                                entry.isLatestCloneRollback -> viewModel.restoreCloneRollback(entry.packageName)
                                entry.hasMainRollbackShortcut -> viewModel.restoreBackup(entry.packageName, entry.ref.id)
                                entry.snapshot != null -> viewModel.restoreSnapshot(entry.packageName)
                                else -> Unit
                            }
                        },
                    )
                }
            }
            BackupDetailAction.DELETE -> UCloneAlertSheet(
                onDismissRequest = { action = null },
                title = { Text("删除这份备份？") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(entry.title)
                        SingleLinePathText(path.orEmpty())
                        Text(indexed?.deleteBlockedReason ?: "删除后不能从这份备份恢复。")
                    }
                },
                confirmButton = {
                    DialogActionButton(
                        "删除",
                        danger = true,
                        enabled = indexed?.canDelete != false,
                        onClick = {
                            action = null
                            when {
                                indexed != null -> {
                                    if (indexed.canDelete) viewModel.deleteBackup(indexed)
                                    Unit
                                }
                                entry.hasMainRollbackShortcut -> viewModel.deleteRestoreBackup(entry.packageName, entry.ref.id)
                                entry.snapshot != null -> viewModel.deleteSnapshot(entry.packageName)
                                else -> Unit
                            }
                        },
                    )
                },
                dismissButton = { DialogActionButton("取消", onClick = { action = null }) },
            )
        }
    }
}

@Composable
internal fun BackupRestoreReview(
    entry: BackupBrowserEntry,
    target: String,
    path: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    UCloneAlertSheet(
        onDismissRequest = onDismiss,
        title = { Text("确认覆盖目标数据") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                BackupWriteRoute(entry, target)
                Text("只覆盖该侧的 App 数据，不做双向同步。覆盖前先建立本次专用回滚。")
                Text("如果写入失败，以历史里的回滚结果为准。")
                if (entry.hasMainRollbackShortcut) {
                    Text(when (entry.rollback?.stateKind) {
                        PassiveBackupStateKind.MAIN -> "此备份标记为 MAIN。"
                        PassiveBackupStateKind.CLONE -> "此备份标记为 CLONE。"
                        null -> "此备份没有可靠的 MAIN / CLONE 标签，请核对来源。"
                    })
                }
                SingleLinePathText(path)
            }
        },
        confirmButton = { DialogActionButton("确认恢复", onClick = onConfirm, primary = true) },
        dismissButton = { DialogActionButton("取消", onClick = onDismiss) },
    )
}

@Composable
private fun BackupWriteRoute(entry: BackupBrowserEntry, target: String) {
    val captured = entry.indexed?.capturedFromUserId?.let { "采集自 user$it" } ?: "采集用户未记录"
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(UCloneRadius.row),
        color = MaterialTheme.ucloneColors.elevatedSurface,
    ) {
        BoxWithConstraints(Modifier.padding(12.dp)) {
            if (maxWidth < 250.dp || useStackedLayoutForLargeText()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    BackupRouteEndpoint("来源备份", entry.title, "${entry.typeLabel} · $captured")
                    BackupRouteEndpoint("写入目标", target)
                }
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    BackupRouteEndpoint("来源备份", entry.title, "${entry.typeLabel} · $captured", Modifier.weight(1f))
                    Icon(Icons.AutoMirrored.Filled.ArrowForward, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
                    BackupRouteEndpoint("写入目标", target, modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun BackupRouteEndpoint(label: String, value: String, subtitle: String? = null, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
        Text(value, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
        if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun TargetChoices(settings: UCloneSettings, current: Int?, onSelect: (Int) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(settings.mainUserId, settings.cloneUserId).distinct().forEach { userId ->
            CompactActionButton(
                settings.userName(userId),
                onClick = { onSelect(userId) },
                modifier = Modifier.fillMaxWidth().semantics { selected = current == userId },
                primary = current == userId,
            )
        }
    }
}

@Composable
private fun EditIndexedBackupSheet(
    backup: BackupEntry,
    settings: UCloneSettings,
    onDismiss: () -> Unit,
    onSave: (String, Int) -> Unit,
) {
    var name by remember(backup.ref) { mutableStateOf(backup.name) }
    var source by remember(backup.ref) { mutableStateOf(backup.sourceUserId ?: settings.mainUserId) }
    UCloneAlertSheet(
        onDismissRequest = onDismiss,
        title = { Text("编辑备份信息") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("实际采集自 ${backup.capturedFromUserId?.let { "user$it" } ?: "未记录"}；下列选项只修改来源标签。")
                TextField(
                    value = name,
                    onValueChange = { value -> name = value.filterNot { it in "\u0000\n\r\t" }.take(80) },
                    label = { Text("备注名称") },
                    singleLine = true,
                )
                TargetChoices(settings, source, onSelect = { source = it })
            }
        },
        confirmButton = { DialogActionButton("保存", onClick = { onSave(name.trim().ifBlank { backup.name }, source) }, primary = true) },
        dismissButton = { DialogActionButton("取消", onClick = onDismiss) },
    )
}

internal fun UCloneSettings.userName(id: Int): String =
    if (id == mainUserId) "主系统 user$id" else "分身系统 user$id"

private fun BackupBrowserEntry.displayPath(root: String): String = indexed?.path?.takeIf { it.isNotBlank() } ?: when (ref.kind) {
    BackupKind.ACTIVE -> "$root/snapshots/$packageName/active"
    BackupKind.HISTORY -> "$root/snapshots/$packageName/history/${ref.id}"
    BackupKind.MANUAL -> "$root/snapshots/$packageName/manual/${ref.id}"
    BackupKind.MAIN_ROLLBACK -> "$root/rollback/$packageName/${ref.id}"
    BackupKind.CLONE_ROLLBACK -> "$root/clone_rollback/$packageName/${ref.id}"
}

private enum class BackupDetailAction { PICK_TARGET, CONFIRM_TARGET, QUICK_RESTORE, EDIT, DELETE }
