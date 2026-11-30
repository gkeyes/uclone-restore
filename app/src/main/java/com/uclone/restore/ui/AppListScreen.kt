package com.uclone.restore.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PendingActions
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SearchOff
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.uclone.restore.model.AppEntry
import com.uclone.restore.sync.AppDataState

@Composable
fun AppListScreen(
    state: UiState,
    viewModel: UCloneViewModel,
    modifier: Modifier,
    openDetail: () -> Unit,
    onOpenHistory: () -> Unit,
    showInlineTaskShortcut: Boolean = true,
) {
    var selectedFilters by remember { mutableStateOf(setOf(AppListFilter.ALL)) }
    val query = remember(state.search) { state.search.trim().lowercase() }
    val apps = remember(state.apps, query, selectedFilters) {
        state.apps.filter {
            val matchesQuery = query.isEmpty() ||
                it.label.lowercase().contains(query) ||
                it.packageName.lowercase().contains(query)
            matchesQuery && selectedFilters.matches(it)
        }
    }
    ScrollableTopLevelContent(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 16.dp,
            top = LocalTopBarContentPadding.current,
            end = 16.dp,
            bottom = LocalBottomBarContentPadding.current,
        ),
        header = {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                ScreenLargeTitle(
                    "应用", "按应用查看两侧安装、数据来源与收藏。",
                    modifier = Modifier.weight(1f).testTag("uclone_top_level_header"),
                )
                if (showInlineTaskShortcut && state.currentTask.task?.status?.isTerminal == false) {
                    UtilityIconButton(
                        imageVector = Icons.Default.PendingActions,
                        contentDescription = "查看当前任务",
                        onClick = onOpenHistory,
                        tint = MaterialTheme.ucloneColors.infoTone.content,
                        framed = true,
                    )
                }
            }
        },
    ) {
        item(key = "app_search") {
            AppCatalogSearch(state.search, viewModel::updateSearch, Modifier.padding(top = UCloneSpacing.sm))
        }
        item(key = "app_controls") {
            Column(Modifier.fillMaxWidth().padding(top = UCloneSpacing.xs)) {
                AppFilterChips(selectedFilters) { selectedFilters = it }
                Text(
                    "${apps.size} 个 App",
                    modifier = Modifier.padding(start = UCloneSpacing.xxs, top = 2.dp).testTag("app_catalog_result_count"),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        item(key = "app_list_gap") { Spacer(Modifier.height(10.dp)) }
        if (apps.isEmpty()) {
            item(key = "app_empty_state") {
                val emptyCatalog = state.apps.isEmpty()
                val canReset = state.search.isNotEmpty() || AppListFilter.ALL !in selectedFilters
                Surface(Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.ucloneColors.groupedSurface) {
                    EmptyState(
                        icon = Icons.Default.SearchOff,
                        title = if (emptyCatalog) "暂无可显示的应用" else "没有匹配的应用",
                        message = when {
                            emptyCatalog -> "应用列表尚无可显示的记录。"
                            AppListFilter.USER in selectedFilters && AppListFilter.SYSTEM in selectedFilters ->
                                "应用不能同时属于用户 App 和系统 App。可以取消一项筛选。"
                            else -> "检查应用名称或包名，也可调整所选筛选。"
                        },
                        tone = StatusTone.NEUTRAL,
                        actionLabel = if (canReset) "清除搜索与筛选" else null,
                        onAction = if (canReset) {
                            {
                                viewModel.updateSearch("")
                                selectedFilters = setOf(AppListFilter.ALL)
                            }
                        } else null,
                    )
                }
            }
        } else {
            itemsIndexed(apps, key = { _, app -> app.packageName }) { index, app ->
                AppRow(
                    app = app,
                    favorite = app.packageName in state.settings.favoritePackages,
                    mainUserId = state.settings.mainUserId,
                    cloneUserId = state.settings.cloneUserId,
                    dataState = state.dataStateFor(app.packageName),
                    first = index == 0,
                    last = index == apps.lastIndex,
                    showDivider = index < apps.lastIndex,
                    onFavorite = { viewModel.toggleFavorite(app.packageName) },
                    onClick = {
                        viewModel.selectPackage(app.packageName)
                        openDetail()
                    },
                )
            }
        }
    }
}

@Composable
private fun AppCatalogSearch(value: String, onChange: (String) -> Unit, modifier: Modifier = Modifier) {
    val focusRequester = remember { FocusRequester() }
    val colors = MaterialTheme.ucloneColors
    val clear: (@Composable () -> Unit)? = if (value.isEmpty()) null else {
        {
            UtilityIconButton(
                imageVector = Icons.Default.Close,
                contentDescription = "清空搜索",
                onClick = {
                    onChange("")
                    focusRequester.requestFocus()
                },
            )
        }
    }
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        modifier = modifier.fillMaxWidth().focusRequester(focusRequester).testTag("app_catalog_search")
            .semantics { contentDescription = "搜索应用名或包名" },
        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(20.dp)) },
        trailingIcon = clear,
        placeholder = {
            val label = if (useStackedLayoutForLargeText()) "应用名或包名" else "搜索应用名或包名"
            Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis)
        },
        textStyle = MaterialTheme.typography.bodyMedium,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        singleLine = true,
        shape = CircleShape,
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = colors.groupedSurface,
            unfocusedContainerColor = colors.groupedSurface,
            focusedBorderColor = colors.infoTone.content,
            unfocusedBorderColor = colors.separator,
        ),
    )
}

private enum class AppListFilter(val label: String) {
    ALL("全部"),
    DUAL_SYSTEM("双系统"),
    USER("用户 App"),
    SYSTEM("系统 App"),
}

private fun Set<AppListFilter>.matches(app: AppEntry): Boolean {
    if (AppListFilter.ALL in this) return true
    return all { filter ->
        when (filter) {
            AppListFilter.ALL -> true
            AppListFilter.DUAL_SYSTEM -> app.user0Installed && app.user10Installed
            AppListFilter.USER -> !app.isSystemApp
            AppListFilter.SYSTEM -> app.isSystemApp
        }
    }
}

private fun Set<AppListFilter>.toggle(filter: AppListFilter): Set<AppListFilter> {
    if (filter == AppListFilter.ALL) return setOf(AppListFilter.ALL)
    val next = if (filter in this) this - filter else (this - AppListFilter.ALL) + filter
    return next.ifEmpty { setOf(AppListFilter.ALL) }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AppFilterChips(selectedFilters: Set<AppListFilter>, onChange: (Set<AppListFilter>) -> Unit) {
    FlowRow(
        modifier = Modifier.fillMaxWidth().testTag("app_catalog_filters"),
        horizontalArrangement = Arrangement.spacedBy(UCloneSpacing.xs),
        verticalArrangement = Arrangement.spacedBy(UCloneSpacing.xxs),
    ) {
        AppListFilter.entries.forEach { filter ->
            val selected = filter in selectedFilters
            FilterChip(
                selected = selected,
                onClick = { onChange(selectedFilters.toggle(filter)) },
                label = { Text(filter.label, style = MaterialTheme.typography.labelMedium) },
                modifier = Modifier.heightIn(min = UCloneSpacing.touchTarget).testTag("app_catalog_filter_${filter.name}"),
                shape = RoundedCornerShape(12.dp),
                border = null,
                colors = FilterChipDefaults.filterChipColors(
                    containerColor = MaterialTheme.ucloneColors.elevatedSurface,
                    labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    selectedContainerColor = MaterialTheme.ucloneColors.groupedSurface,
                    selectedLabelColor = MaterialTheme.colorScheme.primary,
                ),
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AppRow(
    app: AppEntry,
    favorite: Boolean,
    mainUserId: Int,
    cloneUserId: Int,
    dataState: AppDataState,
    first: Boolean,
    last: Boolean,
    showDivider: Boolean,
    onFavorite: () -> Unit,
    onClick: () -> Unit,
) {
    val rowInteraction = remember { MutableInteractionSource() }
    val colors = MaterialTheme.ucloneColors
    val largeText = useStackedLayoutForLargeText()
    val stateColor = when (dataState) {
        AppDataState.Main -> colors.successTone.content
        is AppDataState.Clone -> colors.infoTone.content
        AppDataState.Unknown -> colors.warningTone.content
    }
    Surface(
        modifier = Modifier.fillMaxWidth(),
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
        color = colors.groupedSurface,
        contentColor = MaterialTheme.colorScheme.onSurface,
        shadowElevation = 0.dp,
    ) {
        Column {
            Row(Modifier.fillMaxWidth().padding(end = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Row(
                    modifier = Modifier.weight(1f).heightIn(min = 74.dp).clip(RoundedCornerShape(UCloneRadius.row))
                        .pressFeedback(rowInteraction, fullWidthRow = true)
                        .clickable(interactionSource = rowInteraction, indication = null, role = Role.Button,
                            onClickLabel = "查看${app.label}详情", onClick = onClick)
                        .padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AppIcon(app.packageName, size = 42.dp, cornerRadius = 11.dp)
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(app.label, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold,
                            maxLines = if (largeText) Int.MAX_VALUE else 1, overflow = TextOverflow.Ellipsis)
                        Text(app.packageName, style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(app.installationLabel(mainUserId, cloneUserId), style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                                Box(Modifier.size(5.dp).background(stateColor, CircleShape))
                                Text(dataState.listLabel(), style = MaterialTheme.typography.labelSmall, color = stateColor)
                            }
                        }
                    }
                }
                UtilityIconButton(
                    imageVector = if (favorite) Icons.Default.Star else Icons.Default.StarBorder,
                    contentDescription = if (favorite) "取消收藏${app.label}" else "收藏${app.label}",
                    onClick = onFavorite,
                    modifier = Modifier.semantics { stateDescription = if (favorite) "已收藏" else "未收藏" },
                    tint = if (favorite) colors.warningTone.content else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (showDivider) {
                HorizontalDivider(
                    modifier = Modifier.padding(start = 66.dp),
                    thickness = 0.5.dp,
                    color = colors.separator,
                )
            }
        }
    }
}

private fun AppEntry.installationLabel(mainUserId: Int, cloneUserId: Int): String =
    if (user0Installed && user10Installed) {
        "双系统已安装 · user$mainUserId / user$cloneUserId"
    } else {
        "user$mainUserId ${if (user0Installed) "已安装" else "未安装"} · " +
            "user$cloneUserId ${if (user10Installed) "已安装" else "未安装"}"
    }

private fun AppDataState.listLabel(): String = when (this) {
    AppDataState.Main -> "MAIN · 主数据"
    is AppDataState.Clone -> "CLONE · 分数据"
    AppDataState.Unknown -> "UNKNOWN · 待确认"
}
