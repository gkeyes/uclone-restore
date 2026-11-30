package com.uclone.restore.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.uclone.restore.model.EnvironmentStatus
import com.uclone.restore.model.User10CeState

@Composable
fun DiagnosticsScreen(state: UiState, viewModel: UCloneViewModel, modifier: Modifier) {
    val env = state.environment
    Column(
        modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberCollapsingScrollState())
            .padding(
                start = 16.dp,
                top = LocalTopBarContentPadding.current,
                end = 16.dp,
                bottom = LocalBottomBarContentPadding.current,
            ),
        verticalArrangement = Arrangement.spacedBy(UCloneSpacing.cardGap),
    ) {
        ScreenLargeTitle("环境诊断")
        val rootOk = env?.root?.ok
        val privilegedChecks = env?.takeIf { rootOk == true }
        val unverified = if (env == null) "未检测" else "未确认"
        DiagnosticSummaryPanel(env, onRefresh = viewModel::refreshEnvironment)
        SectionCard("检查结果") {
            DiagnosticCheckRow("Root 授权", rootOk, "已授权 · uid=0", "未通过", unverified)
            DiagnosticCheckRow("工作区", privilegedChecks?.dataAdbWritable?.ok, "可写", "未通过", unverified)
            InfoRow("当前用户", env?.currentUser?.takeIf { it.isNotBlank() && it != "未知" } ?: unverified)
            InfoRow("主系统 user${state.settings.mainUserId}", if (privilegedChecks?.user0Present == true) "存在" else unverified)
            InfoRow("分身系统 user${state.settings.cloneUserId}", if (privilegedChecks?.user10Present == true) "存在" else unverified)
            InfoRow("分身 CE", privilegedChecks?.user10CeState?.userFacingLabel ?: unverified)
            DiagnosticCheckRow("快照目录", privilegedChecks?.snapshotDirReady?.ok, "已准备", "未通过", unverified)
        }
        SectionCard("分身系统控制") {
            ToolRow(
                title = "启动并解锁分身",
                description = "使用已保存凭据，完成后分身保持运行。",
                actionLabel = "解锁",
                icon = Icons.Default.LockOpen,
                onClick = viewModel::unlockCloneWithCredential,
            )
            ToolRow(
                title = "仅启动分身",
                description = "不输入凭据，不切换前台。",
                actionLabel = "启动",
                icon = Icons.Default.PlayArrow,
                onClick = viewModel::startCloneUser,
            )
            ToolRow(
                title = "切换到分身手动解锁",
                description = "切换前台后，请在锁屏上解锁。",
                actionLabel = "切换",
                icon = Icons.Default.Sync,
                onClick = viewModel::switchToCloneUser,
                showDivider = false,
            )
        }
        SectionCard("只读检测") {
            ToolRow(
                title = "分身 CE 检测",
                description = "检查分身私有数据是否可读。",
                actionLabel = "检测",
                icon = Icons.Default.LockOpen,
                onClick = viewModel::probeCloneCe,
            )
            ToolRow(
                title = "分身调试日志",
                description = "生成后，在「历史」中查看日志路径。",
                actionLabel = "生成",
                icon = Icons.Default.Sync,
                onClick = viewModel::debugCloneSystem,
                showDivider = false,
            )
        }
        DiagnosticTechnicalDetails(state.settings.rootDir, privilegedChecks, unverified)
    }
}

@Composable
private fun DiagnosticCheckRow(label: String, result: Boolean?, passed: String, failed: String, unverified: String) {
    val (value, color) = when (result) {
        true -> passed to MaterialTheme.colorScheme.onSurface
        false -> failed to MaterialTheme.colorScheme.error
        null -> unverified to MaterialTheme.colorScheme.onSurfaceVariant
    }
    InfoRow(label, value, valueColor = color)
}

@Composable
private fun DiagnosticTechnicalDetails(rootDir: String, env: EnvironmentStatus?, unverified: String) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    SectionCard("技术详情") {
        CompactActionButton(
            text = if (expanded) "收起详情" else "展开详情",
            onClick = { expanded = !expanded },
            modifier = Modifier.semantics { stateDescription = if (expanded) "已展开" else "已收起" },
        )
        if (expanded) {
            Text("工作区路径", style = MaterialTheme.typography.labelMedium)
            SingleLinePathText(rootDir)
            InfoRow("分身运行状态", env?.user10State?.takeIf { it.isNotBlank() } ?: unverified)
            InfoRow("CE 基础目录", env?.user10CeBaseReadable?.detail ?: unverified)
            InfoRow("DE 基础目录", env?.user10DeBaseReadable?.detail ?: unverified)
        }
    }
}

private enum class DiagnosticStatus(val title: String, val nextStep: String?, val tone: StatusTone) {
    NOT_CHECKED("尚未检测", null, StatusTone.NEUTRAL),
    ROOT_FAILED("Root 检查未通过", "确认 UClone 已获得 Root 授权，再重新检测。", StatusTone.DANGER),
    WORKSPACE_FAILED("工作区检查未通过", "查看未通过的目录和工作区路径。", StatusTone.DANGER),
    USERS_UNCONFIRMED("用户未确认", "核对主系统和分身的用户 ID。", StatusTone.WARNING),
    CLONE_STOPPED("分身未启动", "如需访问分身 CE，请先启动并解锁。", StatusTone.WARNING),
    CLONE_LOCKED("分身未解锁", "如需访问分身 CE，请先解锁。", StatusTone.WARNING),
    CLONE_UNCONFIRMED("分身状态未确认", "运行下方的分身 CE 检测。", StatusTone.WARNING),
    READY("基础环境正常", null, StatusTone.SUCCESS),
}

@Composable
private fun DiagnosticSummaryPanel(env: EnvironmentStatus?, onRefresh: () -> Unit) {
    val status = when {
        env == null -> DiagnosticStatus.NOT_CHECKED
        !env.root.ok -> DiagnosticStatus.ROOT_FAILED
        !env.dataAdbWritable.ok || !env.snapshotDirReady.ok -> DiagnosticStatus.WORKSPACE_FAILED
        !env.user0Present || !env.user10Present -> DiagnosticStatus.USERS_UNCONFIRMED
        env.user10CeState is User10CeState.NotStarted -> DiagnosticStatus.CLONE_STOPPED
        env.user10CeState is User10CeState.StartedLocked -> DiagnosticStatus.CLONE_LOCKED
        env.user10CeState is User10CeState.RunningUnlocked -> DiagnosticStatus.READY
        else -> DiagnosticStatus.CLONE_UNCONFIRMED
    }
    val tone = MaterialTheme.ucloneColors.tone(status.tone)
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.ucloneColors.groupedSurface,
        border = BorderStroke(0.5.dp, tone.content.copy(alpha = 0.20f)),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    modifier = Modifier.size(48.dp),
                    shape = CircleShape,
                    color = tone.container,
                    contentColor = tone.content,
                ) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Icon(
                            when (status) {
                                DiagnosticStatus.NOT_CHECKED -> Icons.Default.Refresh
                                DiagnosticStatus.READY -> Icons.Default.CheckCircle
                                else -> Icons.Default.WarningAmber
                            },
                            contentDescription = null,
                            modifier = Modifier.size(24.dp),
                        )
                    }
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(status.title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                    status.nextStep?.let {
                        Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            CompactActionButton(
                text = if (env == null) "检测环境" else "重新检测",
                icon = Icons.Default.Refresh,
                onClick = onRefresh,
                primary = true,
            )
        }
    }
}
