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
                Text(
                    "${SwitchPolicyText.planLabel(settings)} · ${review.copyCount}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (review.dangerous) MaterialTheme.ucloneColors.dangerTone.content else MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold,
                )
                Text("按顺序覆盖所选 App 数据；不会切换当前 Android 用户。")
                review.preparation?.let { Text(it) }
                review.paths.forEachIndexed { index, path -> RestorePathCard(index + 1, path) }
                ReviewNote("主系统保护", review.mainProtection)
                ReviewNote("分身侧影响", review.cloneProtection)
                ReviewNote("失败后与保留范围", review.failure)
                if (highRisk) {
                    Text(
                        "该 App 可能使用 Keystore 或服务端风控，请确认风险。",
                        color = MaterialTheme.ucloneColors.warning,
                    )
                }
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
            Text("来源：${path.source}", style = MaterialTheme.typography.bodyMedium)
            Text("→ 写入：${path.target}", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun ReviewNote(title: String, detail: String) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            title,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.semantics { heading() },
        )
        Text(detail)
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
