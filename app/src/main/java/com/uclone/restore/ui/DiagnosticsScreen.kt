package com.uclone.restore.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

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
        ScreenLargeTitle("环境诊断", "查看 Root、用户、工作区与分身数据解锁状态。")
        val ready = env?.root?.ok == true &&
            env.user0Present &&
            env.user10Present &&
            env.dataAdbWritable.ok &&
            env.snapshotDirReady.ok
        val rootOk = env?.root?.ok
        fun checkLabel(value: Boolean?, yes: String, no: String): String = when (value) {
            true -> yes
            false -> no
            null -> "未检测"
        }
        DiagnosticSummaryPanel(ready = ready, detected = env != null)
        SectionCard("检查结果") {
            InfoRow("Root 授权", checkLabel(rootOk, "已授权 · uid=0", "不可用"))
            InfoRow("工作区", checkLabel(env?.dataAdbWritable?.ok?.takeIf { rootOk == true }, "可写", "未通过"))
            InfoRow("当前用户", env?.currentUser?.takeIf { it.isNotBlank() } ?: "未检测")
            InfoRow("主系统 user${state.settings.mainUserId}", checkLabel(env?.user0Present?.takeIf { rootOk == true }, "存在", "未确认"))
            InfoRow("分身系统 user${state.settings.cloneUserId}", checkLabel(env?.user10Present?.takeIf { rootOk == true }, "存在", "未确认"))
            InfoRow("分身 CE", env?.user10CeState?.userFacingLabel?.takeIf { rootOk == true } ?: "未检测")
            ToolRow(
                title = "重新检测环境",
                description = "重新读取 Root、用户和工作区状态。",
                actionLabel = "检测",
                icon = Icons.Default.Refresh,
                primary = true,
                onClick = viewModel::refreshEnvironment,
                showDivider = false,
            )
        }
        SectionCard("目录与用户详情") {
            SingleLinePathText(state.settings.rootDir)
            InfoRow("快照目录", checkLabel(env?.snapshotDirReady?.ok?.takeIf { rootOk == true }, "已准备", "未准备"))
            InfoRow("分身运行状态", env?.user10State?.takeIf { it.isNotBlank() && rootOk == true } ?: "未检测")
            InfoRow("CE 基础目录", env?.user10CeBaseReadable?.detail?.takeIf { rootOk == true } ?: "未检测")
            InfoRow("DE 基础目录", env?.user10DeBaseReadable?.detail?.takeIf { rootOk == true } ?: "未检测")
        }
        SectionCard("只读检测") {
            ToolRow(
                title = "检测分身 CE 状态",
                description = "确认 user${state.settings.cloneUserId} 私有数据是否可读。",
                actionLabel = "检测",
                icon = Icons.Default.LockOpen,
                onClick = viewModel::probeCloneCe,
            )
            ToolRow(
                title = "生成分身系统调试日志",
                description = "采集用户状态和目录诊断信息，不执行数据切换。",
                actionLabel = "执行",
                icon = Icons.Default.Sync,
                onClick = viewModel::debugCloneSystem,
                showDivider = false,
            )
        }
        SectionCard("分身系统控制") {
            ToolRow(
                title = "无感启动并解锁分身",
                description = "使用已保存凭据启动并解锁 user${state.settings.cloneUserId}；完成后保持运行。",
                actionLabel = "启动",
                icon = Icons.Default.LockOpen,
                onClick = viewModel::unlockCloneWithCredential,
            )
            ToolRow(
                title = "仅启动分身用户",
                description = "启动 user${state.settings.cloneUserId}，不输入凭据，也不切换前台用户。",
                actionLabel = "启动",
                icon = Icons.Default.PlayArrow,
                onClick = viewModel::startCloneUser,
            )
            ToolRow(
                title = "切换到分身系统解锁",
                description = "把设备前台切换到 user${state.settings.cloneUserId}，由用户完成交互解锁。",
                actionLabel = "切换",
                icon = Icons.Default.Sync,
                onClick = viewModel::switchToCloneUser,
                showDivider = false,
            )
        }
    }
}

@Composable
private fun DiagnosticSummaryPanel(ready: Boolean, detected: Boolean) {
    val accent = if (ready) MaterialTheme.ucloneColors.success else MaterialTheme.ucloneColors.warning
    val container = if (ready) {
        MaterialTheme.ucloneColors.successContainer
    } else {
        MaterialTheme.ucloneColors.warningContainer
    }
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.ucloneColors.groupedSurface,
        border = BorderStroke(0.5.dp, accent.copy(alpha = 0.20f)),
    ) {
        Row(
            Modifier.padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                modifier = Modifier.size(48.dp),
                shape = CircleShape,
                color = container,
                contentColor = accent,
            ) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Icon(
                        if (ready) Icons.Default.CheckCircle else Icons.Default.WarningAmber,
                        contentDescription = null,
                        modifier = Modifier.size(24.dp),
                    )
                }
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    "诊断结论",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    when {
                        !detected -> "尚未检测"
                        ready -> "基础环境正常"
                        else -> "存在需要处理的项目"
                    },
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    when {
                        !detected -> "重新检测后会汇总 Root、用户与工作区状态。"
                        ready -> "Root、目标用户和 UClone 工作区已满足基础条件。"
                        else -> "查看下方失败项；只读检测不会修改 App 数据。"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
