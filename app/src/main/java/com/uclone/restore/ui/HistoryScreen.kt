package com.uclone.restore.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.uclone.restore.model.TaskRecord
import com.uclone.restore.model.TaskStage
import com.uclone.restore.model.TaskStatus
import com.uclone.restore.sync.RestoreSideResult
import com.uclone.restore.sync.TaskOutcome
import com.uclone.restore.util.Formatters
import java.util.Locale

@Composable
fun HistoryScreen(state: UiState, viewModel: UCloneViewModel, modifier: Modifier) {
    var expandedTaskId by remember { mutableStateOf<Long?>(null) }
    val records = state.history
    val selectedPackage = state.selectedPackage
    Box(modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        ScrollableTopLevelContent(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 16.dp,
                top = LocalTopBarContentPadding.current,
                end = 16.dp,
                bottom = LocalBottomBarContentPadding.current,
            ),
            header = {
                TopLevelHeader(
                    title = "历史",
                    description = "已接受的业务任务与执行结果",
                )
            },
        ) {
            item(key = "history_header_gap") { Spacer(Modifier.height(10.dp)) }
            if (records.isEmpty()) {
                item(key = "history_empty_state") {
                    EmptyState(
                        icon = Icons.Default.History,
                        title = "暂无任务记录",
                        message = "执行切换、推送、恢复或维护任务后，结果会显示在这里。",
                    )
                }
            } else {
                itemsIndexed(records, key = { _, task -> task.id }) { index, task ->
                    HistoryTaskRow(
                        task = task,
                        expanded = expandedTaskId == task.id,
                        first = index == 0,
                        last = index == records.lastIndex,
                        showDivider = index < records.lastIndex,
                        selectedPackage = selectedPackage,
                        onToggle = {
                            expandedTaskId = if (expandedTaskId == task.id) null else task.id
                        },
                        onSelectPackage = { viewModel.selectPackage(task.packageName) },
                    )
                }
            }
        }
        TaskMilestoneLiveRegion(state.currentTask.task, Modifier.align(Alignment.CenterEnd))
    }
}

@Composable
internal fun HistoryTaskRow(
    task: TaskRecord,
    expanded: Boolean,
    first: Boolean,
    last: Boolean,
    showDivider: Boolean,
    selectedPackage: String?,
    onToggle: () -> Unit,
    onSelectPackage: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val largeText = useStackedLayoutForLargeText()
    val restoreResult = remember(task) { TaskOutcome.restoreHistoryResult(task) }
    val interactionSource = remember { MutableInteractionSource() }
    Surface(
        onClick = onToggle,
        interactionSource = interactionSource,
        modifier = modifier
            .fillMaxWidth()
            .pressFeedback(interactionSource, fullWidthRow = true),
        color = MaterialTheme.ucloneColors.groupedSurface,
        shape = when {
            first && last -> MaterialTheme.shapes.medium
            first -> RoundedCornerShape(
                topStart = UCloneGroupedCornerRadius,
                topEnd = UCloneGroupedCornerRadius,
            )
            last -> RoundedCornerShape(
                bottomStart = UCloneGroupedCornerRadius,
                bottomEnd = UCloneGroupedCornerRadius,
            )
            else -> RoundedCornerShape(0.dp)
        },
    ) {
        Column {
            Row(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 68.dp)
                    .padding(horizontal = UCloneSpacing.md, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (task.packageName.contains('.')) {
                    AppIcon(task.packageName, size = 36.dp, cornerRadius = 10.dp)
                } else {
                    Surface(
                        modifier = Modifier.size(36.dp),
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.ucloneColors.elevatedSurface,
                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Default.Apps, contentDescription = null, modifier = Modifier.size(19.dp))
                        }
                    }
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        task.type.displayName,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        task.packageName.ifBlank { "系统任务" },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        Formatters.time(task.startedAt),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (largeText) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                            horizontalAlignment = Alignment.Start,
                        ) {
                            StatusBadge(task.status.displayName, task.status.historyColor())
                            task.finishedAt?.let {
                                Text(
                                    formatDuration(it - task.startedAt),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
                if (!largeText) {
                    Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        StatusBadge(task.status.displayName, task.status.historyColor())
                        task.finishedAt?.let {
                            Text(
                                formatDuration(it - task.startedAt),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
                val chevronRotation by animateFloatAsState(
                    targetValue = if (expanded) 180f else 0f,
                    animationSpec = motionSpec(UCloneMotion.spatial()),
                    label = "historyChevron",
                )
                Icon(
                    Icons.Default.ExpandMore,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurface.copy(alpha = UCloneAlpha.tertiary),
                    modifier = Modifier
                        .size(20.dp)
                        .graphicsLayer { rotationZ = chevronRotation },
                )
            }
            restoreResult?.let {
                RestoreSideSummary(it, modifier = Modifier.padding(start = 14.dp, end = 14.dp, bottom = 10.dp))
            }
            AnimatedVisibility(
                visible = expanded,
                enter = expandVertically(motionSpec(UCloneMotion.spatial())) + fadeIn(motionSpec(UCloneMotion.effects())),
                exit = shrinkVertically(motionSpec(UCloneMotion.spatial())) + fadeOut(motionSpec(UCloneMotion.effects())),
            ) {
                Column {
                    HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.ucloneColors.separator)
                    Column(
                        Modifier.padding(start = 14.dp, top = 8.dp, end = 14.dp, bottom = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        InfoRow("开始", Formatters.time(task.startedAt))
                        InfoRow("结束", Formatters.time(task.finishedAt))
                        if (task.metrics.copiedFiles > 0L || task.metrics.copiedBytes > 0L) {
                            InfoRow("复制", "${task.metrics.copiedFiles} 个文件 · ${Formatters.bytes(task.metrics.copiedBytes)}")
                        }
                        task.metrics.targetDowntimeMs?.let { InfoRow("目标 App 停机", formatDuration(it)) }
                        val details = restoreResult?.details ?: task.message
                        if (details.isNotBlank()) InfoRow("结果", details)
                        InfoRow("请求 ID", task.requestId)
                        Text("日志", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        SingleLinePathText(task.logPath)
                        if (task.packageName.isNotBlank() && task.packageName != selectedPackage) {
                            ToolRow(
                                title = "在 App 页面选择此目标",
                                description = "将 ${task.packageName} 设为当前 App，不执行任何数据操作。",
                                actionLabel = "选择",
                                icon = Icons.Default.Apps,
                                onClick = onSelectPackage,
                                showDivider = false,
                            )
                        }
                    }
                }
            }
            if (showDivider) {
                HorizontalDivider(
                    modifier = Modifier.padding(start = 60.dp),
                    thickness = 0.5.dp,
                    color = MaterialTheme.ucloneColors.separator,
                )
            }
        }
    }
}

@Composable
internal fun RestoreSideSummary(result: RestoreSideResult, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(result.main, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
        Text(result.clone, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
    }
}

@Composable
internal fun TaskMilestoneLiveRegion(task: TaskRecord?, modifier: Modifier = Modifier) {
    val rollingBackNow = task?.currentStage == TaskStage.AUTO_ROLLBACK || task?.status == TaskStatus.AUTO_ROLLING_BACK
    var enteredRollback by remember(task?.id) { mutableStateOf(false) }
    LaunchedEffect(task?.id, rollingBackNow) {
        if (rollingBackNow) enteredRollback = true
    }
    val target = task?.let { "${it.type.displayName}，${it.packageName.ifBlank { "系统任务" }}" }.orEmpty()
    val announcement = when {
        task == null || task.status == TaskStatus.ACCEPTED -> ""
        task.status.isTerminal -> {
            val outcome = TaskOutcome.restoreHistoryResult(task)
            val summary = listOfNotNull(outcome?.main, outcome?.clone).joinToString("；")
            "$target：${task.status.displayName}" + if (summary.isBlank()) "" else "。$summary"
        }
        rollingBackNow || enteredRollback -> "$target：正在自动回滚"
        else -> "开始执行：$target"
    }
    // Keep this announcement node outside the lazy list: it doesn't replace or move a focused row.
    Box(
        modifier.size(1.dp).semantics {
            liveRegion = LiveRegionMode.Polite
            contentDescription = announcement
        },
    )
}

@Composable
private fun TaskStatus.historyColor(): Color = when (this) {
    TaskStatus.FAILED,
    TaskStatus.FAILED_FATAL,
    TaskStatus.INTERRUPTED,
    -> MaterialTheme.colorScheme.error

    TaskStatus.SUCCESS_WITH_WARNINGS -> MaterialTheme.ucloneColors.warning
    TaskStatus.ROLLED_BACK,
    TaskStatus.SUCCESS,
    -> MaterialTheme.ucloneColors.success

    TaskStatus.ACCEPTED,
    TaskStatus.RUNNING,
    TaskStatus.AUTO_ROLLING_BACK,
    -> MaterialTheme.colorScheme.primary
}

private fun formatDuration(durationMs: Long): String {
    val seconds = durationMs.coerceAtLeast(0L) / 1_000.0
    return if (seconds < 60) {
        String.format(Locale.US, "%.1f 秒", seconds)
    } else {
        val wholeSeconds = seconds.toLong()
        "${wholeSeconds / 60} 分 ${wholeSeconds % 60} 秒"
    }
}
