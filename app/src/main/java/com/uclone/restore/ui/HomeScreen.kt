package com.uclone.restore.ui

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.uclone.restore.model.AppEntry
import com.uclone.restore.model.StepStatus
import com.uclone.restore.model.TaskStep
import com.uclone.restore.model.UCloneSettings
import com.uclone.restore.model.User10CeState
import com.uclone.restore.sync.AppDataState
import com.uclone.restore.sync.TaskOutcome
import com.uclone.restore.util.Formatters

@Composable
fun HomeScreen(
    state: UiState,
    viewModel: UCloneViewModel,
    modifier: Modifier,
    openDetail: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenDiagnostics: () -> Unit = {},
) {
    var confirm by remember { mutableStateOf<HomeConfirm?>(null) }
    Box(modifier.fillMaxSize()) {
        LazyColumn(
            state = rememberCollapsingLazyListState(),
            modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
            contentPadding = PaddingValues(
                top = LocalTopBarContentPadding.current,
                bottom = LocalBottomBarContentPadding.current,
            ),
            verticalArrangement = Arrangement.spacedBy(UCloneSpacing.cardGap),
        ) {
            item(key = "home_header") {
                TopLevelHeader(
                    title = "UClone",
                    description = "查看双系统状态，切换常用 App 的数据。",
                    taskActive = state.currentTask.task != null,
                    onOpenHistory = onOpenHistory,
                )
            }
            item(key = "environment") { SystemHealthSection(state, viewModel, onOpenDiagnostics) }
            if (state.currentTask.task != null) item(key = "current-task") { CurrentTaskCard(state) }
            item(key = "favorite-apps") {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    SectionLabel("收藏 App", count = state.favoriteApps.size)
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.ucloneColors.groupedSurface,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                    ) {
                        if (state.favoriteApps.isEmpty()) {
                            EmptyState(
                                icon = Icons.Default.StarBorder,
                                title = "暂无收藏",
                                message = "在 App 页面点星标后，常用 App 会显示在这里。",
                            )
                        } else {
                            Column {
                                state.favoriteApps.forEachIndexed { index, app ->
                                    key(app.packageName) {
                                        FavoriteAppRow(
                                            app = app,
                                            dataState = state.dataStateFor(app.packageName),
                                            showDivider = index < state.favoriteApps.lastIndex,
                                            onOpen = {
                                                viewModel.selectPackage(app.packageName)
                                                openDetail()
                                            },
                                            onPush = { confirm = HomeConfirm.Push(app.packageName, app.label) },
                                            onSwitch = { confirm = HomeConfirm.Switch(app.packageName, app.label) },
                                            onRestore = { confirm = HomeConfirm.Restore(app.packageName, app.label) },
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        TaskMilestoneLiveRegion(state.currentTask.task, Modifier.align(Alignment.CenterEnd))
    }
    SheetHost(confirm) { action ->
        HomeConfirmDialog(
            action = action,
            settings = state.settings,
            hasMainReturnPoint = state.restoreBackups.any {
                it.packageName == action.packageName && it.rollbackId == "persistent_main"
            },
            onDismiss = { confirm = null },
            onConfirm = {
                confirm = null
                when (action) {
                    is HomeConfirm.Push -> viewModel.pushMainToClone(action.packageName)
                    is HomeConfirm.Switch -> viewModel.switchToCloneState(action.packageName)
                    is HomeConfirm.Restore -> viewModel.restoreSwitchMainState(action.packageName)
                }
            },
        )
    }
}

@Composable
private fun SystemHealthSection(state: UiState, viewModel: UCloneViewModel, onOpenDiagnostics: () -> Unit) {
    val env = state.environment
    val cloneState = env?.user10CeState
    val cloneRunning = cloneState is User10CeState.StartedLocked || cloneState is User10CeState.RunningUnlocked
    val currentUserId = env?.currentUser?.trim()?.removePrefix("user")?.toIntOrNull()
    val mainUserId = state.settings.mainUserId
    val cloneUserId = state.settings.cloneUserId
    val workspaceReady = env?.let { it.dataAdbWritable.ok && it.snapshotDirReady.ok } == true
    // These are display facts, not new conditions on any action.
    val (title, detail) = when {
        env == null -> "尚未检测" to "重新检测可了解 Root、工作区与双系统状态。"
        !env.root.ok -> "Root 未就绪" to "Root 检查未通过，工作区状态需核查。"
        !workspaceReady -> "工作区需检查" to "工作区写入或备份目录检查未通过。"
        !env.user0Present || !env.user10Present -> "用户状态需检查" to "尚未确认主系统与分身用户均存在。"
        cloneState is User10CeState.StartedLocked -> "分身未解锁" to "Root 和工作区正常，分身 CE 数据暂不可用。"
        cloneState is User10CeState.NotStarted -> "分身未启动" to "Root 和工作区正常，分身尚未运行。"
        cloneState is User10CeState.RunningUnlocked -> "环境就绪" to "Root 已授权，备份目录可写。"
        else -> "分身状态需检查" to "Root 和工作区正常，分身数据解锁状态未确认。"
    }
    val ready = env?.root?.ok == true && workspaceReady && env.user0Present && env.user10Present &&
        cloneState is User10CeState.RunningUnlocked
    val colors = MaterialTheme.ucloneColors
    val tone = colors.tone(
        when {
            env == null -> StatusTone.NEUTRAL
            ready -> StatusTone.SUCCESS
            else -> StatusTone.WARNING
        },
    )
    val mainSummary = when {
        env == null -> "尚未检测"
        currentUserId == mainUserId -> "当前 Android 用户"
        !env.user0Present -> "用户未确认"
        currentUserId == null -> "用户存在，当前用户未确认"
        else -> "用户存在，非当前用户"
    }
    val cloneSummary = when {
        env == null -> "尚未检测"
        !env.root.ok && !env.user10Present -> "分身用户未确认"
        else -> cloneState?.userFacingLabel ?: "状态未知"
    }
    val cloneStatus = if (currentUserId == cloneUserId) "当前 Android 用户 · $cloneSummary" else cloneSummary
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        SectionLabel("运行环境")
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.medium,
            color = colors.groupedSurface,
            contentColor = MaterialTheme.colorScheme.onSurface,
        ) {
            BoxWithConstraints(Modifier.fillMaxWidth().padding(16.dp)) {
                val stack = useStackedLayoutForLargeText() || maxWidth < 248.dp
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                            Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Surface(
                            modifier = Modifier.size(44.dp),
                            shape = CircleShape,
                            color = tone.container,
                            contentColor = tone.content,
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    when {
                                        env == null -> Icons.Default.Info
                                        ready -> Icons.Default.CheckCircle
                                        else -> Icons.Default.WarningAmber
                                    },
                                    contentDescription = null,
                                    modifier = Modifier.size(22.dp),
                                )
                            }
                        }
                    }
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        StatusBadge(
                            when (env?.root?.ok) {
                                true -> "Root 正常"
                                false -> "Root 未就绪"
                                null -> "Root 未检测"
                            },
                            if (env?.root?.ok == true) colors.success else tone.content,
                        )
                        StatusBadge(
                            when {
                                env == null -> "工作区未检测"
                                !env.root.ok -> "工作区未确认"
                                !env.dataAdbWritable.ok -> "工作区不可写"
                                !env.snapshotDirReady.ok -> "备份目录未就绪"
                                else -> "工作区可写"
                            },
                            if (workspaceReady && env?.root?.ok == true) colors.success else tone.content,
                        )
                    }
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(UCloneRadius.row),
                        color = colors.elevatedSurface,
                    ) {
                        if (stack) {
                            Column {
                                HealthUserCell("主系统", mainUserId, mainSummary, Icons.Default.PhoneAndroid)
                                HorizontalDivider(thickness = 0.5.dp, color = colors.separator)
                                HealthUserCell("分身系统", cloneUserId, cloneStatus, Icons.Default.Apps)
                            }
                        } else {
                            Row {
                                HealthUserCell("主系统", mainUserId, mainSummary, Icons.Default.PhoneAndroid, Modifier.weight(1f))
                                HealthUserCell("分身系统", cloneUserId, cloneStatus, Icons.Default.Apps, Modifier.weight(1f))
                            }
                        }
                    }
                    if (currentUserId != null && currentUserId != mainUserId && currentUserId != cloneUserId) {
                        Text(
                            "当前 Android 用户：user$currentUserId",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    val actionModifier = if (stack) Modifier.fillMaxWidth() else Modifier
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        InlineActionButton("重新检测", viewModel::refreshEnvironment, actionModifier, icon = Icons.Default.Refresh)
                        InlineActionButton("环境诊断", onOpenDiagnostics, actionModifier, icon = Icons.Default.Info)
                        if (env != null) {
                            InlineActionButton(
                                text = if (cloneRunning) "关闭分身" else "启动分身",
                                onClick = if (cloneRunning) viewModel::stopCloneUser else viewModel::startCloneUser,
                                modifier = actionModifier,
                                danger = cloneRunning,
                                icon = if (cloneRunning) Icons.Default.PowerSettingsNew else Icons.Default.PlayArrow,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HealthUserCell(label: String, id: Int, status: String, icon: ImageVector, modifier: Modifier = Modifier) {
    Row(
        modifier.padding(10.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Surface(
            modifier = Modifier.size(30.dp),
            shape = RoundedCornerShape(UCloneRadius.small),
            color = MaterialTheme.ucloneColors.groupedSurface,
            contentColor = MaterialTheme.colorScheme.primary,
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(icon, contentDescription = null, modifier = Modifier.size(17.dp))
            }
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(label, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
            Text("user$id", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(status, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
        }
    }
}

@Composable
internal fun CurrentTaskCard(state: UiState) {
    val task = state.currentTask.task ?: return
    val largeText = useStackedLayoutForLargeText()
    val restoreResult = TaskOutcome.restoreHistoryResult(task)
    val activeStep = if (restoreResult == null) {
        task.currentStage?.let { TaskStep(it.displayLabel, StepStatus.RUNNING) }
            ?: state.currentTask.steps.firstOrNull { it.status == StepStatus.RUNNING }
            ?: state.currentTask.steps.lastOrNull { it.status == StepStatus.SUCCESS }
    } else null
    SectionCard("当前任务") {
        if (largeText) {
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(task.packageName, fontWeight = FontWeight.SemiBold)
                Text(
                    "${task.type.displayName} · ${task.status.displayName}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                activeStep?.let { StatusBadge(it.label, it.status.homeBadgeColor()) }
            }
        } else {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(task.packageName, fontWeight = FontWeight.SemiBold)
                    Text(
                        "${task.type.displayName} · ${task.status.displayName}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                activeStep?.let { StatusBadge(it.label, it.status.homeBadgeColor()) }
            }
        }
        restoreResult?.let {
            RestoreSideSummary(it, modifier = Modifier.padding(vertical = 6.dp))
        }
        if (state.busy) LinearProgressIndicator(Modifier.fillMaxWidth())
    }
}

@Composable
private fun FavoriteAppRow(
    app: AppEntry,
    dataState: AppDataState,
    showDivider: Boolean,
    onOpen: () -> Unit,
    onPush: () -> Unit,
    onSwitch: () -> Unit,
    onRestore: () -> Unit,
) {
    var menuExpanded by remember { mutableStateOf(false) }
    val largeText = useStackedLayoutForLargeText()
    val actionLabel = when (dataState) {
        AppDataState.Main -> "切换"
        is AppDataState.Clone -> "还原"
        AppDataState.Unknown -> "检查"
    }
    val action = when (dataState) {
        AppDataState.Main -> onSwitch
        is AppDataState.Clone -> onRestore
        AppDataState.Unknown -> onOpen
    }
    val rowInteraction = remember { MutableInteractionSource() }
    Surface(
        onClick = onOpen,
        interactionSource = rowInteraction,
        modifier = Modifier.fillMaxWidth().pressFeedback(rowInteraction, fullWidthRow = true),
        color = Color.Transparent,
        shadowElevation = 0.dp,
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = UCloneSpacing.md, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AppIcon(app.packageName, size = 38.dp, cornerRadius = 10.dp)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(app.label, fontWeight = FontWeight.SemiBold)
                    Text(
                        app.packageName,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        "${dataState.compactLabel()} · ${Formatters.kilobytes(app.snapshotSizeKb)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = dataState.color(),
                        fontWeight = FontWeight.Medium,
                    )
                }
                if (!largeText) {
                    CompactActionButton(
                        text = actionLabel,
                        onClick = action,
                        primary = dataState != AppDataState.Unknown,
                    )
                }
                Box {
                    UtilityIconButton(
                        imageVector = Icons.Default.MoreHoriz,
                        contentDescription = "更多操作",
                        onClick = { menuExpanded = true },
                    )
                    DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                        DropdownMenuItem(
                            text = { Text("推送当前主系统数据到分身") },
                            leadingIcon = { Icon(Icons.Default.Upload, contentDescription = null) },
                            onClick = {
                                menuExpanded = false
                                onPush()
                            },
                        )
                        DropdownMenuItem(
                            text = { Text("查看 App 详情") },
                            onClick = {
                                menuExpanded = false
                                onOpen()
                            },
                        )
                    }
                }
            }
            if (largeText) {
                CompactActionButton(
                    text = actionLabel,
                    onClick = action,
                    modifier = Modifier.fillMaxWidth(),
                    primary = dataState != AppDataState.Unknown,
                )
            }
        }
    }
    if (showDivider) {
        HorizontalDivider(
            modifier = Modifier.padding(start = 64.dp),
            thickness = 0.5.dp,
            color = MaterialTheme.ucloneColors.separator,
        )
    }
}

private fun AppDataState.compactLabel(): String = when (this) {
    AppDataState.Main -> "MAIN 主数据"
    is AppDataState.Clone -> "CLONE 分数据"
    AppDataState.Unknown -> "UNKNOWN 状态未知"
}

@Composable
private fun AppDataState.color(): Color = when (this) {
    AppDataState.Main -> MaterialTheme.ucloneColors.success
    is AppDataState.Clone -> MaterialTheme.colorScheme.primary
    AppDataState.Unknown -> MaterialTheme.ucloneColors.warning
}

private sealed class HomeConfirm {
    abstract val packageName: String

    data class Push(override val packageName: String, val label: String) : HomeConfirm()
    data class Switch(override val packageName: String, val label: String) : HomeConfirm()
    data class Restore(override val packageName: String, val label: String) : HomeConfirm()
}

@Composable
private fun HomeConfirmDialog(
    action: HomeConfirm,
    settings: UCloneSettings,
    hasMainReturnPoint: Boolean,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    val (title, body) = when (action) {
        is HomeConfirm.Push -> "推送到分身" to "来源：user${settings.mainUserId} 当前 ${action.label} 数据。\n目标：user${settings.cloneUserId} 分身 App 数据。\n保护：执行前保存分身回滚。\n后果：覆盖分身当前数据，不改变首页切换标记。"
        is HomeConfirm.Switch -> "切换到分身态" to SwitchPolicyText.switchToCloneConfirmation(settings, hasMainReturnPoint)
        is HomeConfirm.Restore -> {
            RestoreReviewSheet(settings, action.label, action.packageName, onDismiss, onConfirm)
            return
        }
    }
    UCloneAlertSheet(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(body) },
        confirmButton = { DialogActionButton("继续", onConfirm, primary = true) },
        dismissButton = { DialogActionButton("取消", onDismiss) },
    )
}

@Composable
private fun StepStatus.homeBadgeColor(): Color = when (this) {
    StepStatus.SUCCESS -> MaterialTheme.ucloneColors.success
    StepStatus.FAILED -> MaterialTheme.colorScheme.onErrorContainer
    StepStatus.RUNNING -> MaterialTheme.ucloneColors.warning
    StepStatus.PENDING -> MaterialTheme.ucloneColors.neutral
}
