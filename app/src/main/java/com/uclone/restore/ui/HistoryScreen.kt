package com.uclone.restore.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.History
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.uclone.restore.model.TaskRecord
import com.uclone.restore.model.TaskStage
import com.uclone.restore.model.TaskStatus
import com.uclone.restore.sync.RestoreSideResult
import com.uclone.restore.sync.TaskOutcome
import com.uclone.restore.util.Formatters
import java.util.Locale

internal enum class HistoryResultFilter(val label: String) {
    ALL("全部"),
    COMPLETED("已完成"),
    WARNINGS("有警告"),
    FAILED_OR_ROLLED_BACK("失败 / 回滚"),
    ;

    fun matches(status: TaskStatus): Boolean = this == ALL || this == when (status) {
        TaskStatus.ACCEPTED, TaskStatus.RUNNING, TaskStatus.AUTO_ROLLING_BACK -> ALL
        TaskStatus.SUCCESS -> COMPLETED
        TaskStatus.SUCCESS_WITH_WARNINGS -> WARNINGS
        TaskStatus.FAILED, TaskStatus.FAILED_FATAL, TaskStatus.ROLLED_BACK, TaskStatus.INTERRUPTED -> FAILED_OR_ROLLED_BACK
    }
}

// ScrollableTopLevelContent emits one header item, including the active card and filters.
internal fun historyTaskItemIndex(records: List<TaskRecord>, taskId: Long?): Int? =
    taskId?.let { id -> records.indexOfFirst { it.id == id }.takeIf { it >= 0 }?.plus(1) }

internal fun historyActivePhase(task: TaskRecord): String? = when (task.status) {
    TaskStatus.ACCEPTED -> "等待任务开始"
    TaskStatus.RUNNING -> task.currentStage?.displayLabel ?: "暂未报告"
    TaskStatus.AUTO_ROLLING_BACK -> TaskStage.AUTO_ROLLBACK.displayLabel
    else -> null
}

/** [initialTaskId] is an entry hint, applied once per visit once the persisted record is available. */
@Composable
fun HistoryScreen(
    state: UiState,
    viewModel: UCloneViewModel,
    modifier: Modifier,
    initialTaskId: Long? = null,
) {
    var expandedTaskId by rememberSaveable { mutableStateOf<Long?>(null) }
    var filter by rememberSaveable { mutableStateOf(HistoryResultFilter.ALL) }
    var appliedEntryId by rememberSaveable(initialTaskId) { mutableStateOf<Long?>(null) }
    val listState = rememberLazyListState()
    val records = state.history
    val visibleRecords = remember(records, filter) { records.filter { filter.matches(it.status) } }
    val selectedPackage = state.selectedPackage
    val task = state.currentTask.task
    val phase = task?.let(::historyActivePhase)
    val taskLabel = if (task != null && phase != null) {
        state.apps.firstOrNull { it.packageName == task.packageName }?.label
    } else null
    val entryIndex = remember(initialTaskId, records) { historyTaskItemIndex(records, initialTaskId) }
    // Keep the jump target below the compact floating title when the list has scrolled.
    val scrollHeadroomPx = with(LocalDensity.current) { 56.dp.roundToPx() }
    LaunchedEffect(initialTaskId, entryIndex, filter, listState, scrollHeadroomPx) {
        if (initialTaskId == null || entryIndex == null || appliedEntryId == initialTaskId) return@LaunchedEffect
        if (filter != HistoryResultFilter.ALL) {
            filter = HistoryResultFilter.ALL
            return@LaunchedEffect
        }
        expandedTaskId = initialTaskId
        listState.scrollToItem(entryIndex, scrollOffset = -scrollHeadroomPx)
        appliedEntryId = initialTaskId
    }

    Box(modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        ScrollableTopLevelContent(
            modifier = Modifier.fillMaxSize(),
            state = listState,
            contentPadding = PaddingValues(
                start = 16.dp,
                top = LocalTopBarContentPadding.current,
                end = 16.dp,
                bottom = LocalBottomBarContentPadding.current,
            ),
            header = {
                Column(Modifier.padding(bottom = 10.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    ScreenLargeTitle("历史")
                    if (task != null && phase != null) HistoryCurrentTask(task, phase, taskLabel)
                    HistoryResultControls(filter, visibleRecords.size, onFilter = { filter = it })
                }
            },
        ) {
            if (visibleRecords.isEmpty()) {
                item(key = "history_empty_state") {
                    if (records.isEmpty()) {
                        EmptyState(
                            icon = Icons.Default.History,
                            title = "暂无任务记录",
                            message = "执行任务后，可在这里查看结果。",
                        )
                    } else {
                        EmptyState(
                            icon = Icons.Default.History,
                            title = "这个筛选下没有记录",
                            message = "其他结果可能在全部记录中。",
                            actionLabel = "查看全部",
                            onAction = { filter = HistoryResultFilter.ALL },
                        )
                    }
                }
            } else {
                itemsIndexed(visibleRecords, key = { _, task -> task.id }) { index, record ->
                    HistoryTaskRow(
                        task = record,
                        expanded = expandedTaskId == record.id,
                        first = index == 0,
                        last = index == visibleRecords.lastIndex,
                        showDivider = index < visibleRecords.lastIndex,
                        selectedPackage = selectedPackage,
                        onToggle = { expandedTaskId = if (expandedTaskId == record.id) null else record.id },
                        onSelectPackage = { viewModel.selectPackage(record.packageName) },
                    )
                }
            }
        }
        TaskMilestoneLiveRegion(task, Modifier.align(Alignment.CenterEnd))
    }
}

@Composable
private fun HistoryCurrentTask(task: TaskRecord, phase: String, appLabel: String?) {
    val displayStatus = if (task.status == TaskStatus.RUNNING && task.currentStage == TaskStage.AUTO_ROLLBACK) {
        TaskStatus.AUTO_ROLLING_BACK
    } else task.status
    val target = task.packageName.ifBlank { "系统任务" }
    SectionCard("当前任务") {
        Column(Modifier.padding(vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(task.type.displayName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text(
                    appLabel?.takeIf { it.isNotBlank() && it != target }?.let { "$it · $target" } ?: target,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                StatusBadge(displayStatus.displayName, displayStatus.historyColor())
            }
            HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.ucloneColors.separator)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                if (task.status != TaskStatus.ACCEPTED) {
                    CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                }
                Text("当前阶段：$phase", style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

@Composable
private fun HistoryResultControls(
    selectedFilter: HistoryResultFilter,
    visibleCount: Int,
    onFilter: (HistoryResultFilter) -> Unit,
) {
    val colors = MaterialTheme.ucloneColors
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(5.dp)) {
        SectionHeaderText("任务记录", Modifier.semantics { heading() })
        Surface(shape = RoundedCornerShape(UCloneRadius.row), color = colors.elevatedSurface) {
            FlowRow(
                Modifier.selectableGroup().padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                HistoryResultFilter.entries.forEach { filter ->
                    val selected = selectedFilter == filter
                    val interactions = remember { MutableInteractionSource() }
                    Surface(
                        modifier = Modifier
                            .heightIn(min = UCloneSpacing.touchTarget)
                            .widthIn(min = UCloneSpacing.touchTarget)
                            .pressFeedback(interactions)
                            .selectable(
                                selected = selected,
                                interactionSource = interactions,
                                indication = null,
                                role = Role.RadioButton,
                                onClick = { onFilter(filter) },
                            ),
                        shape = RoundedCornerShape(UCloneRadius.control),
                        color = if (selected) colors.groupedSurface else Color.Transparent,
                        contentColor = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    ) {
                        Box(Modifier.padding(horizontal = 10.dp, vertical = 8.dp), contentAlignment = Alignment.Center) {
                            Text(filter.label, style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center)
                        }
                    }
                }
            }
        }
        Text(
            "$visibleCount 条记录",
            modifier = Modifier.padding(horizontal = 4.dp),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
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
    val needsReview = task.status.isTerminal && task.status != TaskStatus.SUCCESS
    val interactionSource = remember { MutableInteractionSource() }
    Surface(
        onClick = onToggle,
        interactionSource = interactionSource,
        modifier = modifier
            .fillMaxWidth()
            .pressFeedback(interactionSource, fullWidthRow = true)
            .semantics { stateDescription = if (expanded) "详情已展开" else "详情已收起" },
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
            if (!expanded && needsReview) {
                Text(
                    if (task.logPath.isBlank()) "展开查看详情" else "展开查看详情和日志",
                    modifier = Modifier.padding(start = 14.dp, end = 14.dp, bottom = 10.dp),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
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
                        val details = restoreResult?.details ?: task.message
                        if (details.isNotBlank()) {
                            HistoryDetailLabel("结果详情")
                            Text(details, style = MaterialTheme.typography.bodyMedium)
                        }
                        HistoryDetailLabel("任务日志路径")
                        if (task.logPath.isNotBlank()) {
                            SingleLinePathText(task.logPath)
                        } else {
                            Text("未记录", style = MaterialTheme.typography.bodySmall)
                        }
                        InfoRow("请求 ID", task.requestId)
                        task.finishedAt?.let { InfoRow("结束时间", Formatters.time(it)) }
                        if (task.metrics.copiedFiles > 0L || task.metrics.copiedBytes > 0L) {
                            InfoRow("已复制", "${task.metrics.copiedFiles} 个文件 · ${Formatters.bytes(task.metrics.copiedBytes)}")
                        }
                        task.metrics.targetDowntimeMs?.let { InfoRow("目标 App 停机", formatDuration(it)) }
                        if (task.packageName.isNotBlank() && task.packageName != selectedPackage) {
                            ToolRow(
                                title = "在 App 页选择此目标",
                                description = "只更改选择，不操作数据。",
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
private fun HistoryDetailLabel(text: String) {
    Text(
        text,
        modifier = Modifier.semantics { heading() },
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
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

    TaskStatus.SUCCESS_WITH_WARNINGS,
    TaskStatus.ROLLED_BACK,
    -> MaterialTheme.ucloneColors.warning

    TaskStatus.SUCCESS -> MaterialTheme.ucloneColors.success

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
