package com.uclone.restore.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.PendingActions
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.Security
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.uclone.restore.model.AppEntry
import com.uclone.restore.model.StepStatus
import com.uclone.restore.model.TaskRecord
import com.uclone.restore.model.TaskStatus
import com.uclone.restore.model.TaskStep
import com.uclone.restore.model.TaskType
import com.uclone.restore.model.UCloneSettings
import com.uclone.restore.model.User10CeState
import com.uclone.restore.sync.AppDataState
import com.uclone.restore.sync.TaskOutcome
import com.uclone.restore.util.Formatters

@Composable
internal fun HomeScreen(
    state: UiState,
    viewModel: UCloneViewModel,
    modifier: Modifier,
    openDetail: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenDiagnostics: () -> Unit,
    onOpenApps: () -> Unit,
    onOpenBackupCategory: (BackupBrowseCategory) -> Unit,
    onOpenRecentTask: (Long) -> Unit,
    showInlineTaskShortcut: Boolean = true,
) {
    var confirm by remember { mutableStateOf<HomeConfirm?>(null) }
    val taskActive = state.currentTask.task?.status?.isTerminal == false
    val recentTask = remember(state.history) {
        state.history.asSequence().filter { it.status.isTerminal }.maxWithOrNull(
            compareBy<TaskRecord> { it.finishedAt?.takeIf { time -> time > 0L } ?: it.startedAt }.thenBy { it.id },
        )
    }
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
                HomeWorkbenchHeading(
                    taskActive = taskActive && showInlineTaskShortcut,
                    onOpenHistory = onOpenHistory,
                )
            }
            item(key = "environment") { SystemHealthSection(state, viewModel, onOpenDiagnostics) }
            if (taskActive) item(key = "current-task") { CurrentTaskCard(state) }
            item(key = "favorite-apps") {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    HomeSectionHeading("收藏 App", count = state.favoriteApps.size) {
                        HomeLinkAction("全部应用", onOpenApps)
                    }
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
                                message = "在应用列表点星标，常用 App 会显示在这里。",
                                actionLabel = "浏览应用",
                                onAction = onOpenApps,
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
            item(key = "recent-task") {
                RecentTaskSection(
                    task = recentTask,
                    appLabel = state.apps.firstOrNull { it.packageName == recentTask?.packageName }?.label,
                    onOpenHistory = onOpenHistory,
                    onOpenRecentTask = onOpenRecentTask,
                )
            }
            item(key = "backup-overview") { BackupOverviewSection(state, onOpenBackupCategory) }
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
private fun HomeWorkbenchHeading(taskActive: Boolean, onOpenHistory: () -> Unit) {
    Column(
        Modifier.fillMaxWidth().testTag("uclone_top_level_header").staggerEnter().padding(horizontal = 2.dp),
        verticalArrangement = Arrangement.spacedBy(UCloneSpacing.xxs),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "工作台",
                modifier = Modifier.weight(1f).semantics { heading() },
                style = MaterialTheme.typography.headlineLarge,
            )
            if (taskActive) {
                UtilityIconButton(
                    imageVector = Icons.Default.PendingActions,
                    contentDescription = "查看当前任务",
                    onClick = onOpenHistory,
                    tint = MaterialTheme.ucloneColors.infoTone.content,
                    framed = true,
                )
            }
        }
        Text("查看双系统状态，切换常用 App 的数据。", style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun HomeSectionHeading(title: String, count: Int? = null, actions: @Composable () -> Unit) {
    val label: @Composable () -> Unit = {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(title, Modifier.semantics { heading() }, style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (count != null) {
                Surface(shape = CircleShape, color = Color.Transparent,
                    border = BorderStroke(0.5.dp, MaterialTheme.ucloneColors.separator)) {
                    Text("$count", Modifier.padding(horizontal = 6.dp, vertical = 1.dp),
                        style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
    BoxWithConstraints(Modifier.fillMaxWidth().padding(start = 12.dp, end = 2.dp)) {
        if (useStackedLayoutForLargeText() || maxWidth < 274.dp) {
            Column {
                label()
                FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) { actions() }
            }
        } else {
            val actionsMax = maxWidth - 90.dp
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f)) { label() }
                FlowRow(
                    modifier = Modifier.widthIn(max = actionsMax),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) { actions() }
            }
        }
    }
}

@Composable
private fun HomeLinkAction(text: String, onClick: () -> Unit, leading: ImageVector? = null) {
    val interaction = remember { MutableInteractionSource() }
    Surface(
        onClick = onClick,
        interactionSource = interaction,
        modifier = Modifier.heightIn(min = UCloneSpacing.touchTarget).widthIn(min = UCloneSpacing.touchTarget)
            .pressFeedback(interaction).semantics { role = Role.Button },
        shape = CircleShape,
        color = Color.Transparent,
        contentColor = MaterialTheme.ucloneColors.infoTone.content,
    ) {
        Row(Modifier.padding(horizontal = 6.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
            if (leading != null) Icon(leading, contentDescription = null, modifier = Modifier.size(16.dp))
            Text(text, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
            if (leading == null) Icon(Icons.Default.ChevronRight, contentDescription = null, modifier = Modifier.size(16.dp))
        }
    }
}

@Composable
private fun HomeStatusPill(label: String, tone: StatusTone) {
    val colors = MaterialTheme.ucloneColors.tone(tone)
    Surface(shape = CircleShape, color = colors.container, contentColor = colors.content) {
        Row(Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(6.dp).background(colors.content, CircleShape))
            Text(label, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun HomeIconTile(icon: ImageVector, tone: StatusTone, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.ucloneColors.tone(tone)
    Surface(modifier.size(36.dp), shape = RoundedCornerShape(UCloneRadius.small),
        color = colors.container, contentColor = colors.content) {
        Box(contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(19.dp))
        }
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
    // Display the checked facts, not new preconditions for any operation.
    val title = when {
        env == null -> "尚未检测"
        !env.root.ok -> "Root 未就绪"
        !workspaceReady -> "工作区需检查"
        !env.user0Present || !env.user10Present -> "用户状态需检查"
        cloneState is User10CeState.StartedLocked -> "分身未解锁"
        cloneState is User10CeState.NotStarted -> "分身未启动"
        cloneState is User10CeState.RunningUnlocked -> "环境就绪"
        else -> "分身状态需检查"
    }
    val rootFact = when (env?.root?.ok) {
        true -> "Root 已授权"
        false -> "Root 检查未通过"
        null -> "Root 未检测"
    }
    val workspaceFact = when {
        env == null -> "工作区未检测"
        !env.root.ok -> "工作区未确认"
        !env.dataAdbWritable.ok -> "工作区不可写"
        !env.snapshotDirReady.ok -> "工作区可写，备份目录未就绪"
        else -> "备份目录可写"
    }
    val ready = env?.root?.ok == true && workspaceReady && env.user0Present && env.user10Present &&
        cloneState is User10CeState.RunningUnlocked
    val colors = MaterialTheme.ucloneColors
    val badgeTone = when {
        env == null -> StatusTone.NEUTRAL
        !env.root.ok -> StatusTone.DANGER
        ready -> StatusTone.SUCCESS
        else -> StatusTone.WARNING
    }
    val mainSummary = when {
        env == null -> "尚未检测"
        currentUserId == mainUserId -> "当前用户"
        !env.user0Present -> "用户未确认"
        currentUserId == null -> "存在，当前用户未确认"
        else -> "非当前用户"
    }
    val cloneSummary = when {
        env == null -> "尚未检测"
        !env.root.ok && !env.user10Present -> "分身用户未确认"
        cloneState is User10CeState.RunningUnlocked -> "数据已解锁"
        else -> cloneState?.userFacingLabel ?: "状态未知"
    }
    val cloneStatus = if (currentUserId == cloneUserId) "当前用户 · $cloneSummary" else cloneSummary
    val rim = colors.infoTone.content.copy(alpha = 0.14f)
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        HomeSectionHeading("运行环境") {
            HomeLinkAction("查看环境诊断", onOpenDiagnostics)
            HomeLinkAction("重新检测", viewModel::refreshEnvironment, Icons.Default.Refresh)
        }
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.medium,
            border = BorderStroke(1.dp, rim),
            color = colors.groupedSurface,
            contentColor = MaterialTheme.colorScheme.onSurface,
        ) {
            BoxWithConstraints(
                Modifier.fillMaxWidth().background(Brush.horizontalGradient(listOf(
                    colors.groupedSurface,
                    lerp(colors.groupedSurface, colors.infoTone.container, 0.64f),
                ))).padding(start = 12.dp, end = 12.dp, top = 16.dp, bottom = 8.dp),
            ) {
                val stack = useStackedLayoutForLargeText() || maxWidth < 248.dp
                val artworkWidth = ((maxWidth + 24.dp) * 0.45f).coerceAtMost(230.dp)
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(Modifier.fillMaxWidth().padding(horizontal = 4.dp)) {
                        if (!stack) {
                            HomeEnvironmentArtwork(
                                Modifier.align(Alignment.CenterEnd).size(artworkWidth, 112.dp)
                                    .testTag("home_environment_artwork"),
                            )
                        }
                        // The SVG has empty space on its left. Text is painted above it and can use that space.
                        Column(
                            Modifier.align(Alignment.CenterStart).fillMaxWidth(if (stack) 1f else 0.66f),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            HomeStatusPill(when {
                                env == null -> "未检测"
                                ready -> "检查通过"
                                else -> "需检查"
                            }, badgeTone)
                            Text(title, style = MaterialTheme.typography.titleLarge)
                            Text("$rootFact，$workspaceFact。", style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(UCloneRadius.row),
                        color = colors.raised,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                        border = BorderStroke(0.5.dp, rim),
                    ) {
                        val cloneTone = when {
                            ready -> StatusTone.SUCCESS
                            env == null -> StatusTone.NEUTRAL
                            else -> StatusTone.WARNING
                        }
                        val mainCell: @Composable (Modifier) -> Unit = { cellModifier ->
                            HealthUserCell("主系统", mainUserId, mainSummary, HomeEnvironmentGlyphs.Main,
                                StatusTone.INFO, "home_main_user_icon", cellModifier)
                        }
                        val cloneCell: @Composable (Modifier) -> Unit = { cellModifier ->
                            HealthUserCell("分身系统", cloneUserId, cloneStatus, HomeEnvironmentGlyphs.Clone,
                                cloneTone, "home_clone_user_icon", cellModifier)
                        }
                        if (stack) {
                            Column {
                                mainCell(Modifier.fillMaxWidth())
                                HorizontalDivider(thickness = 0.5.dp, color = rim)
                                cloneCell(Modifier.fillMaxWidth())
                            }
                        } else {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                mainCell(Modifier.weight(1f))
                                Spacer(Modifier.width(1.dp).height(24.dp).background(rim))
                                cloneCell(Modifier.weight(1f))
                            }
                        }
                    }
                    if (currentUserId != null && currentUserId != mainUserId && currentUserId != cloneUserId) {
                        Text(
                            "当前 Android 用户：user$currentUserId",
                            modifier = Modifier.padding(horizontal = 4.dp),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (env != null) {
                        InlineActionButton(
                            text = if (cloneRunning) "关闭分身" else "启动分身",
                            onClick = if (cloneRunning) viewModel::stopCloneUser else viewModel::startCloneUser,
                            modifier = Modifier.align(Alignment.End),
                            danger = cloneRunning,
                            icon = if (cloneRunning) Icons.Default.PowerSettingsNew else Icons.Default.PlayArrow,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HealthUserCell(
    label: String,
    id: Int,
    status: String,
    icon: ImageVector,
    tone: StatusTone,
    iconTag: String,
    modifier: Modifier = Modifier,
) {
    val tile = MaterialTheme.ucloneColors.tone(tone)
    Row(
        modifier.heightIn(min = 60.dp).padding(horizontal = 8.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Surface(
            modifier = Modifier.size(30.dp).testTag(iconTag),
            shape = RoundedCornerShape(UCloneRadius.small),
            color = tile.container,
            contentColor = tile.content,
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
            }
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(label, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
            Text("user$id · $status", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun RecentTaskSection(
    task: TaskRecord?,
    appLabel: String?,
    onOpenHistory: () -> Unit,
    onOpenRecentTask: (Long) -> Unit,
) {
    val colors = MaterialTheme.ucloneColors
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        HomeSectionHeading("最近任务") { HomeLinkAction("查看历史", onOpenHistory) }
        if (task == null) {
            Surface(modifier = Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.medium, color = colors.groupedSurface) {
                Row(Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    HomeIconTile(Icons.Outlined.History, StatusTone.NEUTRAL)
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text("暂无已结束的任务", style = MaterialTheme.typography.titleSmall)
                        Text("任务结束后，结果会显示在这里。", style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        } else {
            RecentTaskCard(task, appLabel, onClick = { onOpenRecentTask(task.id) })
        }
    }
}

@Composable
private fun RecentTaskCard(task: TaskRecord, appLabel: String?, onClick: () -> Unit) {
    val colors = MaterialTheme.ucloneColors
    val qualifier = appLabel?.takeIf { it.isNotBlank() } ?: task.packageName.ifBlank { "系统任务" }
    val time = (task.finishedAt?.takeIf { it > 0L } ?: task.startedAt.takeIf { it > 0L })
        ?.let(Formatters::time) ?: "时间未记录"
    val restore = remember(task) { TaskOutcome.restoreHistoryResult(task) }
    val interaction = remember { MutableInteractionSource() }
    val glyph = when (task.type) {
        TaskType.PUSH_MAIN_TO_CLONE -> Icons.Default.Upload
        TaskType.BACKUP_USER_STATE, TaskType.CAPTURE_SNAPSHOT_FROM_CLONE -> Icons.Outlined.PhotoCamera
        else -> Icons.Outlined.History
    }
    val identity: @Composable (Modifier) -> Unit = { modifier ->
        Row(modifier, horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            HomeIconTile(glyph, StatusTone.INFO)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(task.type.displayName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Text("$qualifier · $time", style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
    Surface(
        onClick = onClick,
        interactionSource = interaction,
        modifier = Modifier.fillMaxWidth().pressFeedback(interaction, fullWidthRow = true).semantics { role = Role.Button },
        shape = MaterialTheme.shapes.medium,
        color = colors.groupedSurface,
        contentColor = MaterialTheme.colorScheme.onSurface,
    ) {
        BoxWithConstraints(Modifier.fillMaxWidth().padding(14.dp)) {
            val stack = useStackedLayoutForLargeText() || maxWidth < 252.dp
            Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                if (stack) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        identity(Modifier.fillMaxWidth())
                        HomeStatusPill(task.status.displayName, task.status.homeTone())
                    }
                } else {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.Top) {
                        identity(Modifier.weight(1f))
                        HomeStatusPill(task.status.displayName, task.status.homeTone())
                    }
                }
                HorizontalDivider(thickness = 0.5.dp, color = colors.separator)
                if (restore != null) RestoreSideSummary(restore)
                val details = if (restore != null) restore.details else task.message.ifBlank { "此条记录没有结果说明。" }
                if (details.isNotBlank()) {
                    Text(details, style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = if (stack) 4 else 3, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

private fun TaskStatus.homeTone(): StatusTone = when (this) {
    TaskStatus.SUCCESS -> StatusTone.SUCCESS
    TaskStatus.SUCCESS_WITH_WARNINGS, TaskStatus.ROLLED_BACK -> StatusTone.WARNING
    TaskStatus.FAILED, TaskStatus.FAILED_FATAL, TaskStatus.INTERRUPTED -> StatusTone.DANGER
    TaskStatus.ACCEPTED, TaskStatus.RUNNING, TaskStatus.AUTO_ROLLING_BACK -> StatusTone.INFO
}

@Composable
private fun BackupOverviewSection(state: UiState, onOpen: (BackupBrowseCategory) -> Unit) {
    val counts = remember(state.backups, state.apps, state.restoreBackups, state.cloneRollbackBackups) {
        browseBackups(state).groupingBy { it.category }.eachCount()
    }
    val colors = MaterialTheme.ucloneColors
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        HomeSectionHeading("备份概览") {
            HomeLinkAction("查看数据", { onOpen(BackupBrowseCategory.ALL) })
        }
        Surface(modifier = Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.medium, color = colors.groupedSurface) {
            Column {
                BackupOverviewRow(BackupBrowseCategory.ACTIVE, "命名备份、主动快照及其历史", Icons.Outlined.PhotoCamera,
                    StatusTone.INFO, counts[BackupBrowseCategory.ACTIVE] ?: 0, onOpen)
                HorizontalDivider(Modifier.padding(start = 60.dp), thickness = 0.5.dp, color = colors.separator)
                BackupOverviewRow(BackupBrowseCategory.MAIN, "MAIN 返回点、事务回滚与旧版备份", Icons.Outlined.Security,
                    StatusTone.SUCCESS, counts[BackupBrowseCategory.MAIN] ?: 0, onOpen)
                HorizontalDivider(Modifier.padding(start = 60.dp), thickness = 0.5.dp, color = colors.separator)
                BackupOverviewRow(BackupBrowseCategory.CLONE, "覆盖分身前保存的数据", Icons.Outlined.ContentCopy,
                    StatusTone.NEUTRAL, counts[BackupBrowseCategory.CLONE] ?: 0, onOpen)
            }
        }
    }
}

@Composable
private fun BackupOverviewRow(
    category: BackupBrowseCategory,
    description: String,
    icon: ImageVector,
    tone: StatusTone,
    count: Int,
    onOpen: (BackupBrowseCategory) -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    Row(
        Modifier.fillMaxWidth().heightIn(min = 62.dp)
            .pressFeedback(interaction, fullWidthRow = true)
            .clickable(interactionSource = interaction, indication = null, role = Role.Button,
                onClickLabel = "查看${category.label}") { onOpen(category) }
            .padding(horizontal = 14.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        HomeIconTile(icon, tone)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(category.label, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Text(description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Text("$count", style = MaterialTheme.typography.titleMedium)
        Icon(Icons.Default.ChevronRight, contentDescription = null, modifier = Modifier.size(16.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant)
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
    val actions: @Composable () -> Unit = {
        HomeFavoriteAction(app.label, actionLabel, action, dataState != AppDataState.Unknown)
        FavoriteOverflow(app.label, onPush, onOpen)
    }
    BoxWithConstraints(Modifier.fillMaxWidth().padding(end = 4.dp)) {
        val stack = useStackedLayoutForLargeText() || maxWidth < 294.dp
        if (stack) {
            Column {
                FavoriteIdentity(app, dataState, onOpen, wrap = true, modifier = Modifier.fillMaxWidth())
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically) { actions() }
            }
        } else {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                FavoriteIdentity(app, dataState, onOpen, wrap = false, modifier = Modifier.weight(1f))
                actions()
            }
        }
    }
    if (showDivider) {
        HorizontalDivider(
            modifier = Modifier.padding(start = 66.dp),
            thickness = 0.5.dp,
            color = MaterialTheme.ucloneColors.separator,
        )
    }
}

@Composable
private fun FavoriteIdentity(app: AppEntry, dataState: AppDataState, onOpen: () -> Unit, wrap: Boolean, modifier: Modifier) {
    val interaction = remember { MutableInteractionSource() }
    val stateColor = dataState.color()
    Row(
        modifier.heightIn(min = 74.dp).clip(RoundedCornerShape(UCloneRadius.row))
            .pressFeedback(interaction, fullWidthRow = true)
            .clickable(interactionSource = interaction, indication = null, role = Role.Button,
                onClickLabel = "查看${app.label}详情", onClick = onOpen)
            .padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AppIcon(app.packageName, size = 42.dp, cornerRadius = 11.dp)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(app.label, style = MaterialTheme.typography.titleMedium,
                maxLines = if (wrap) Int.MAX_VALUE else 1, overflow = TextOverflow.Ellipsis)
            Text(app.packageName, style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = if (wrap) Int.MAX_VALUE else 1, overflow = TextOverflow.Ellipsis)
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(5.dp).background(stateColor, CircleShape))
                val size = app.snapshotSizeKb?.let { " · ${Formatters.kilobytes(it)}" }.orEmpty()
                Text(dataState.compactLabel() + size, style = MaterialTheme.typography.labelSmall, color = stateColor)
            }
        }
    }
}

@Composable
private fun HomeFavoriteAction(appLabel: String, label: String, onClick: () -> Unit, primary: Boolean) {
    val interaction = remember { MutableInteractionSource() }
    val haptic = rememberHaptics()
    val colors = MaterialTheme.ucloneColors.tone(if (primary) StatusTone.INFO else StatusTone.NEUTRAL)
    Box(
        Modifier.widthIn(min = 54.dp).heightIn(min = UCloneSpacing.touchTarget).clip(CircleShape)
            .pressFeedback(interaction)
            .clickable(interactionSource = interaction, indication = null, role = Role.Button,
                onClickLabel = "$label $appLabel") {
                if (primary) haptic(UCloneHaptic.Confirm)
                onClick()
            },
        contentAlignment = Alignment.Center,
    ) {
        Surface(shape = CircleShape, color = colors.container, contentColor = colors.content) {
            Text(label, Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun FavoriteOverflow(appLabel: String, onPush: () -> Unit, onOpen: () -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        UtilityIconButton(
            imageVector = Icons.Default.MoreHoriz,
            contentDescription = "$appLabel 更多操作",
            onClick = { expanded = true },
        )
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            DropdownMenuItem(
                text = { Text("推送当前主系统数据到分身") },
                leadingIcon = { Icon(Icons.Default.Upload, contentDescription = null) },
                onClick = { expanded = false; onPush() },
            )
            DropdownMenuItem(
                text = { Text("查看 App 详情") },
                onClick = { expanded = false; onOpen() },
            )
        }
    }
}

private fun AppDataState.compactLabel(): String = when (this) {
    AppDataState.Main -> "MAIN · 主数据"
    is AppDataState.Clone -> "CLONE · 分数据"
    AppDataState.Unknown -> "UNKNOWN · 待确认"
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
