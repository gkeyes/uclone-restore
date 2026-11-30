package com.uclone.restore.ui

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.uclone.restore.model.UCloneSettings

@Composable
internal fun RestoreReviewSheet(
    settings: UCloneSettings,
    appLabel: String,
    packageName: String,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
    highRisk: Boolean = false,
) {
    val review = SwitchPolicyText.restoreReview(settings)
    UCloneAlertSheet(
        onDismissRequest = onDismiss,
        title = { Text("还原主系统态") },
        text = {
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        appLabel.ifBlank { packageName.ifBlank { "目标 App" } },
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    if (packageName.isNotBlank() && packageName != appLabel) {
                        Text(packageName, style = MaterialTheme.typography.bodySmall)
                    }
                }
                RestoreReviewDetails(settings, review, highRisk)
            }
        },
        // The host scrolls the body, keeping these actions visible at narrow widths and large fonts.
        confirmButton = {
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                if (useStackedLayoutForLargeText() || maxWidth < 280.dp) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        RestoreConfirmButton(review, onConfirm, Modifier.fillMaxWidth())
                        DialogActionButton("取消", onDismiss, modifier = Modifier.fillMaxWidth())
                    }
                } else {
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        DialogActionButton("取消", onDismiss)
                        RestoreConfirmButton(review, onConfirm)
                    }
                }
            }
        },
    )
}

@Composable
private fun RestoreReviewDetails(settings: UCloneSettings, review: RestoreReviewText, highRisk: Boolean) {
    val syncsClone = review.plan.syncsCloneUser
    val danger = MaterialTheme.ucloneColors.dangerTone.content
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        ReviewHeading("本次方案")
        Text(
            "${SwitchPolicyText.planLabel(settings)} · ${review.copyCount}",
            style = MaterialTheme.typography.bodyMedium,
            color = if (review.dangerous) danger else MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.SemiBold,
        )
    }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        ReviewHeading("覆盖顺序")
        review.paths.forEachIndexed { index, path -> RestorePathCard(index + 1, path) }
    }
    ReviewNote("影响") {
        Text(
            if (syncsClone) "覆盖两侧所选 App 数据；不备份分身原数据。"
            else "只覆盖主系统所选 App 数据；不读写分身 App 数据。",
        )
        Text("不会切换当前 Android 用户。")
    }
    ReviewNote("保护", color = if (review.dangerous) danger else MaterialTheme.colorScheme.onSurface) {
        if (review.dangerous) {
            Text("不保存临时检查点；主系统无法自动回滚。")
        } else {
            Text("先保存主系统当前分数据的临时检查点。只保护主系统，不保证进程终止或断电后可恢复。")
            if (!syncsClone) Text("当前分数据不会同步；还原成功后尝试清理检查点。")
        }
    }
    ReviewNote("失败", color = if (review.dangerous) danger else MaterialTheme.colorScheme.onSurface) {
        if (syncsClone) Text("同步失败：不还原 MAIN，分身数据可能不完整。")
        Text(
            if (review.dangerous) "主系统开始写入后若失败，标为 UNKNOWN，需人工处理。"
            else "还原遇到受控失败时，尝试把主系统回滚到操作前的 CLONE。",
        )
        if (syncsClone) Text("还原失败不会撤销已完成的分身同步。")
    }
    if (highRisk) {
        ReviewNote("App 风险", color = MaterialTheme.ucloneColors.warning) {
            Text("该 App 可能使用 Keystore 或受服务端风控影响。")
        }
    }
}

@Composable
private fun RestorePathCard(step: Int, path: RestoreWritePath) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(UCloneRadius.control),
        color = MaterialTheme.ucloneColors.elevatedSurface,
        contentColor = MaterialTheme.colorScheme.onSurface,
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(
                "$step · ${path.title}",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.semantics { heading() },
            )
            RestorePathEndpoint("来源", path.source)
            RestorePathEndpoint("目标", path.target, emphasized = true)
        }
    }
}

@Composable
private fun RestorePathEndpoint(label: String, value: String, emphasized: Boolean = false) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            value,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (emphasized) FontWeight.SemiBold else FontWeight.Normal,
        )
    }
}

@Composable
private fun ReviewHeading(title: String, color: Color = MaterialTheme.colorScheme.onSurface) {
    Text(
        title,
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.SemiBold,
        color = color,
        modifier = Modifier.semantics { heading() },
    )
}

@Composable
private fun ReviewNote(
    title: String,
    color: Color = MaterialTheme.colorScheme.onSurface,
    content: @Composable () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        ReviewHeading(title, color)
        content()
    }
}

@Composable
private fun RestoreConfirmButton(review: RestoreReviewText, onConfirm: () -> Unit, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.ucloneColors
    val interactions = remember { MutableInteractionSource() }
    val haptic = rememberHaptics()
    Surface(
        onClick = {
            haptic(UCloneHaptic.Confirm)
            onConfirm()
        },
        modifier = modifier
            .heightIn(min = 52.dp)
            .pressFeedback(interactions)
            .semantics {
                role = Role.Button
                if (review.dangerous) stateDescription = "危险操作"
            },
        color = if (review.dangerous) colors.dangerTone.container else colors.actionPrimary,
        contentColor = if (review.dangerous) colors.dangerTone.content else colors.onActionPrimary,
        shape = RoundedCornerShape(UCloneRadius.button),
        interactionSource = interactions,
    ) {
        Text(
            review.confirmLabel,
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp),
            style = MaterialTheme.typography.labelLarge,
            textAlign = TextAlign.Center,
        )
    }
}
