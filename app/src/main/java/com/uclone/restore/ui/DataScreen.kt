package com.uclone.restore.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Inbox
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.uclone.restore.util.Formatters
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val BackupListTime = DateTimeFormatter.ofPattern("MM/dd HH:mm", Locale.ROOT)

private fun formatBackupListTime(millis: Long): String =
    BackupListTime.format(Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()))

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun DataScreen(
    state: UiState,
    modifier: Modifier,
    selectedCategory: BackupBrowseCategory,
    onSelectCategory: (BackupBrowseCategory) -> Unit,
    onOpenBackup: (BackupBrowserEntry) -> Unit,
    onOpenApps: () -> Unit,
) {
    val entries = remember(state.backups, state.apps, state.restoreBackups, state.cloneRollbackBackups) { browseBackups(state) }
    val appNames = remember(state.apps) { state.apps.associate { it.packageName to it.label } }
    val groups = remember(entries, selectedCategory) {
        entries.filter { selectedCategory == BackupBrowseCategory.ALL || it.category == selectedCategory }
            .groupBy { it.category }
    }
    val visibleCount = groups.values.sumOf { it.size }

    ScrollableTopLevelContent(
        modifier = modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(
            start = UCloneSpacing.gutter, end = UCloneSpacing.gutter,
            top = LocalTopBarContentPadding.current, bottom = LocalBottomBarContentPadding.current,
        ),
        header = { ScreenLargeTitle("数据", "按用途查看命名备份、快照和回滚点。") },
    ) {
        item(key = "backup_filter") {
            Column(Modifier.padding(top = UCloneSpacing.xs, bottom = UCloneSpacing.sm)) {
                FlowRow(
                    modifier = Modifier.fillMaxWidth().selectableGroup(),
                    horizontalArrangement = Arrangement.spacedBy(UCloneSpacing.xs),
                ) {
                    BackupBrowseCategory.entries.forEach { category ->
                        FilterChip(
                            selected = category == selectedCategory,
                            onClick = { onSelectCategory(category) },
                            label = { Text(category.label, style = MaterialTheme.typography.labelMedium) },
                            modifier = Modifier.heightIn(min = UCloneSpacing.touchTarget).testTag("backup_filter_${category.name}"),
                            shape = CircleShape,
                        )
                    }
                }
                Text(
                    "$visibleCount 份备份",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = UCloneSpacing.xxs, top = UCloneSpacing.xxs),
                )
            }
        }
        if (visibleCount == 0) {
            item(key = "backup_empty") {
                val wholeLibraryEmpty = entries.isEmpty()
                Surface(
                    modifier = Modifier.fillMaxWidth().testTag("backup_empty"),
                    color = MaterialTheme.ucloneColors.groupedSurface,
                    shape = MaterialTheme.shapes.medium,
                ) {
                    EmptyState(
                        icon = Icons.Default.Inbox,
                        title = if (wholeLibraryEmpty) "暂无备份" else "这一类暂时没有备份",
                        message = if (wholeLibraryEmpty) "前往应用详情可建立备份。" else "可以查看其它用途的备份。",
                        tone = StatusTone.NEUTRAL,
                        actionLabel = if (wholeLibraryEmpty) "前往应用" else "查看全部",
                        onAction = if (wholeLibraryEmpty) onOpenApps else { { onSelectCategory(BackupBrowseCategory.ALL) } },
                    )
                }
            }
        }
        BackupBrowseCategory.entries.filter { it != BackupBrowseCategory.ALL }.forEach { category ->
            val rows = groups[category].orEmpty()
            if (rows.isNotEmpty()) {
                item(key = "backup_group_${category.name}") {
                    SectionHeaderText("${category.label} · ${rows.size}", Modifier.padding(top = UCloneSpacing.xs, bottom = UCloneSpacing.xs))
                }
                itemsIndexed(rows, key = { _, entry -> "backup:${entry.key}" }) { index, entry ->
                    BackupBrowseRow(
                        entry = entry,
                        appName = appNames[entry.packageName] ?: entry.packageName,
                        first = index == 0,
                        last = index == rows.lastIndex,
                        onClick = { onOpenBackup(entry) },
                    )
                }
            }
        }
        item(key = "storage_explanation") {
            StorageExplanation(
                rootDir = state.settings.rootDir,
                modifier = Modifier.padding(top = UCloneSpacing.md),
            )
        }
    }
}

@Composable
internal fun BackupBrowseRow(entry: BackupBrowserEntry, appName: String, first: Boolean, last: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(
        topStart = if (first) UCloneRadius.card else 0.dp,
        topEnd = if (first) UCloneRadius.card else 0.dp,
        bottomStart = if (last) UCloneRadius.card else 0.dp,
        bottomEnd = if (last) UCloneRadius.card else 0.dp,
    )
    val tone = MaterialTheme.ucloneColors.tone(when (entry.category) {
        BackupBrowseCategory.MAIN -> StatusTone.SUCCESS
        BackupBrowseCategory.CLONE -> StatusTone.NEUTRAL
        else -> StatusTone.INFO
    })
    val icon = when (entry.category) {
        BackupBrowseCategory.MAIN -> Icons.Outlined.Shield
        BackupBrowseCategory.CLONE -> Icons.Outlined.ContentCopy
        else -> Icons.Outlined.Inventory2
    }
    val stacked = useStackedLayoutForLargeText()
    val size = entry.sizeKb?.let(Formatters::kilobytes)
    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().testTag("backup_row_${entry.key}"),
        shape = shape,
        color = MaterialTheme.ucloneColors.groupedSurface,
    ) {
        Column {
            Row(
                modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp).padding(horizontal = 14.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.size(36.dp).background(tone.container, RoundedCornerShape(10.dp)), contentAlignment = Alignment.Center) {
                    Icon(icon, null, Modifier.size(20.dp), tint = tone.content)
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(entry.title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    val source = entry.indexed?.sourceUserId?.let { "user$it" } ?: "未标记"
                    val time = entry.createdAt?.let(::formatBackupListTime)
                    val metadata = listOfNotNull("$appName · 来源 $source", time, size.takeIf { stacked })
                    Text(metadata.joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (!stacked && size != null) {
                    Text(size, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Icon(Icons.Filled.ChevronRight, contentDescription = null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (!last) HorizontalDivider(Modifier.padding(start = 60.dp), 0.5.dp, MaterialTheme.ucloneColors.separator)
        }
    }
}

@Composable
private fun StorageExplanation(rootDir: String, modifier: Modifier = Modifier) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    SectionCard("本地工作区", modifier = modifier) {
        ToolRow(
            title = "存储说明",
            description = "区分命名备份、固定 MAIN 返回点和事务回滚。",
            actionLabel = if (expanded) "收起" else "展开",
            icon = Icons.Outlined.Inventory2,
            onClick = { expanded = !expanded },
            showDivider = false,
        )
        if (expanded) {
            Column(Modifier.padding(top = UCloneSpacing.xs), verticalArrangement = Arrangement.spacedBy(UCloneSpacing.xs)) {
                SingleLinePathText(rootDir)
                SingleLinePathText("$rootDir/snapshots/<包名>")
                SingleLinePathText("$rootDir/rollback/<包名>")
                SingleLinePathText("$rootDir/clone_rollback/<包名>")
                Text(
                    "固定 MAIN 返回点用来还原主数据。事务回滚只保护一次操作，两者不是同一份。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
