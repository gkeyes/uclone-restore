package com.uclone.restore.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.PendingActions
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScaffoldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.uclone.restore.launcher.LauncherShortcutRequest
import com.uclone.restore.model.BackupKind
import com.uclone.restore.model.BackupRef
import kotlin.math.abs
import kotlin.math.roundToInt

internal enum class Destination(val label: String, val icon: ImageVector?, val dockIcon: ImageVector? = icon) {
    HOME("首页", Icons.Default.Home, UCloneNavIcons.Home),
    APPS("应用", Icons.Default.Apps, UCloneNavIcons.Apps),
    DATA("数据", Icons.Default.Assessment, UCloneNavIcons.Archive),
    HISTORY("历史", Icons.Default.History, UCloneNavIcons.History),
    SETTINGS("设置", Icons.Default.Settings, UCloneNavIcons.Settings),
    DIAGNOSTICS("诊断", Icons.Default.Terminal),
    DETAIL("App 详情", null),
    DATA_DETAIL("备份详情", null),
}

private enum class NavigationLayout { COMPACT, MEDIUM, EXPANDED }

/** One "large title scrolled away" flag per destination, written by the screen's scroll state. */
private class TitleCollapseStates {
    private val states = mutableMapOf<Destination, MutableState<Boolean>>()
    operator fun get(destination: Destination): MutableState<Boolean> =
        states.getOrPut(destination) { mutableStateOf(false) }
}

internal val topLevelDestinations = listOf(
    Destination.HOME,
    Destination.APPS,
    Destination.DATA,
    Destination.HISTORY,
    Destination.SETTINGS,
)

@Composable
fun UCloneApp(
    viewModel: UCloneViewModel,
    launcherShortcutRequest: LauncherShortcutRequest? = null,
    onLauncherShortcutHandled: () -> Unit = {},
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, viewModel) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) viewModel.refreshTaskHistory()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    UCloneAppContent(state, viewModel, rememberUCloneAppearance(), launcherShortcutRequest, onLauncherShortcutHandled)
}

/** Renders the supplied snapshot without fetching device state on resume. */
@Composable
internal fun UCloneAppContent(
    state: UiState,
    viewModel: UCloneViewModel,
    appearance: MutableState<UCloneAppearance>,
    launcherShortcutRequest: LauncherShortcutRequest? = null,
    onLauncherShortcutHandled: () -> Unit = {},
) {
    var destination by rememberSaveable { mutableStateOf(Destination.HOME) }
    var previousTopLevelDestination by rememberSaveable { mutableStateOf(Destination.HOME) }
    var dataDetailPackage by rememberSaveable { mutableStateOf<String?>(null) }
    var dataDetailId by rememberSaveable { mutableStateOf<String?>(null) }
    var dataDetailKind by rememberSaveable { mutableStateOf<BackupKind?>(null) }
    var dataCategory by rememberSaveable { mutableStateOf(BackupBrowseCategory.ALL) }
    var dataDetailOrigin by rememberSaveable { mutableStateOf(Destination.DATA) }
    var diagnosticsOrigin by rememberSaveable { mutableStateOf(Destination.SETTINGS) }
    var historyEntryId by rememberSaveable { mutableStateOf<Long?>(null) }
    val detailRef = dataDetailKind?.let { kind -> dataDetailId?.let { BackupRef(kind, it) } }
    val taskActive = state.currentTask.task?.status?.isTerminal == false
    val titleCollapseStates = remember { TitleCollapseStates() }
    val titleCollapsed = titleCollapseStates[destination]

    UCloneTheme(appearance = appearance.value) {
        LaunchedEffect(launcherShortcutRequest) {
            launcherShortcutRequest?.let { request ->
                previousTopLevelDestination = Destination.HOME
                historyEntryId = null
                destination = Destination.HOME
                viewModel.handleLauncherFavoriteShortcut(request.packageName)
                onLauncherShortcutHandled()
            }
        }

        val navigateBack = {
            destination = navigationBackTarget(destination, previousTopLevelDestination, dataDetailOrigin, diagnosticsOrigin)
        }
        BackHandler(enabled = destination !in topLevelDestinations) {
            navigateBack()
        }

        BoxWithConstraints(Modifier.fillMaxSize()) {
            val layout = when {
                maxWidth < 600.dp -> NavigationLayout.COMPACT
                maxWidth < 840.dp -> NavigationLayout.MEDIUM
                else -> NavigationLayout.EXPANDED
            }
            val selectDestination: (Destination) -> Unit = { item ->
                historyEntryId = null
                previousTopLevelDestination = item
                destination = item
            }
            val openHistory = { selectDestination(Destination.HISTORY) }
            val content: @Composable (Modifier) -> Unit = { modifier ->
                DestinationContent(
                    destination = destination,
                    state = state,
                    viewModel = viewModel,
                    modifier = modifier,
                    appearance = appearance.value,
                    onAppearanceChange = { appearance.value = it },
                    openAppDetail = {
                        previousTopLevelDestination = destination.takeIf { it in topLevelDestinations }
                            ?: previousTopLevelDestination
                        destination = Destination.DETAIL
                    },
                    openBackupDetail = { entry, origin ->
                        dataDetailPackage = entry.packageName
                        dataDetailId = entry.ref.id
                        dataDetailKind = entry.ref.kind
                        dataDetailOrigin = origin
                        destination = Destination.DATA_DETAIL
                    },
                    openDiagnostics = {
                        diagnosticsOrigin = if (destination == Destination.HOME) Destination.HOME else Destination.SETTINGS
                        destination = Destination.DIAGNOSTICS
                    },
                    openApps = { selectDestination(Destination.APPS) },
                    openSettings = { selectDestination(Destination.SETTINGS) },
                    openDataCategory = { category ->
                        dataCategory = category
                        selectDestination(Destination.DATA)
                    },
                    onOpenHistory = openHistory,
                    openRecentTask = { id ->
                        selectDestination(Destination.HISTORY)
                        historyEntryId = id
                    },
                    onBackToBackups = navigateBack,
                    dataCategory = dataCategory,
                    onDataCategoryChange = { dataCategory = it },
                    dataDetailPackage = dataDetailPackage,
                    dataDetailRef = detailRef,
                    historyEntryId = historyEntryId,
                    showInlineTaskShortcut = layout != NavigationLayout.COMPACT,
                    titleCollapseState = { target -> titleCollapseStates[target] },
                )
            }

            val sideSelection = when (destination) {
                Destination.DATA_DETAIL -> dataDetailOrigin
                Destination.DIAGNOSTICS -> diagnosticsOrigin
                else -> destination
            }
            // The shortcut chooses the opposite of the rendered palette, including SYSTEM mode.
            val quickThemeTarget = if (MaterialTheme.colorScheme.background.luminance() < 0.5f) {
                UCloneThemeMode.LIGHT
            } else {
                UCloneThemeMode.DARK
            }
            when (layout) {
                NavigationLayout.COMPACT -> CompactShell(
                    destination = destination,
                    title = when (destination) {
                        Destination.HOME -> "工作台"
                        Destination.DIAGNOSTICS -> "环境诊断"
                        Destination.DETAIL -> state.selectedApp?.label ?: destination.label
                        Destination.DATA_DETAIL -> dataDetailPackage
                            ?.let { packageName -> state.apps.firstOrNull { it.packageName == packageName }?.label }
                            ?: destination.label
                        else -> destination.label
                    },
                    taskActive = taskActive,
                    titleCollapsed = titleCollapsed.value,
                    quickThemeTarget = quickThemeTarget,
                    onToggleTheme = { appearance.value = appearance.value.copy(mode = quickThemeTarget) },
                    onSelect = selectDestination,
                    onBack = navigateBack,
                    onOpenHistory = openHistory,
                    content = content,
                )
                NavigationLayout.MEDIUM -> SideShell(
                    destination = destination,
                    selectedSection = sideSelection,
                    taskActive = taskActive,
                    expanded = false,
                    onSelect = selectDestination,
                    onBack = navigateBack,
                    onOpenHistory = openHistory,
                    content = content,
                )
                NavigationLayout.EXPANDED -> SideShell(
                    destination = destination,
                    selectedSection = sideSelection,
                    taskActive = taskActive,
                    expanded = true,
                    onSelect = selectDestination,
                    onBack = navigateBack,
                    onOpenHistory = openHistory,
                    content = content,
                )
            }
        }
    }
}

@Composable
private fun CompactShell(
    destination: Destination,
    title: String,
    taskActive: Boolean,
    titleCollapsed: Boolean,
    quickThemeTarget: UCloneThemeMode,
    onToggleTheme: () -> Unit,
    onSelect: (Destination) -> Unit,
    onBack: () -> Unit,
    onOpenHistory: () -> Unit,
    content: @Composable (Modifier) -> Unit,
) {
    val isTopLevel = destination in topLevelDestinations
    // Compact chrome and its scroll viewport share these insets. The compact Scaffold must
    // not reapply status/navigation padding, and the page must still draw behind the glass.
    val chromeInsets = WindowInsets.systemBars.union(WindowInsets.displayCutout)
    val safePadding = chromeInsets.asPaddingValues()
    val safeTop = safePadding.calculateTopPadding()
    val topContentPadding = safeTop + CompactChromeHeight + UCloneSpacing.sm
    val restingBottomPadding = safePadding.calculateBottomPadding() + if (isTopLevel) {
        FloatingTabBarHeight + FloatingTabBarBottomGap + UCloneSpacing.sm
    } else {
        UCloneSpacing.md
    }
    // Do not lift the dock over a keyboard or add the navigation inset to the keyboard twice.
    val keyboardBottom = WindowInsets.ime.asPaddingValues().calculateBottomPadding()
    val bottomContentPadding = if (keyboardBottom > 0.dp) maxOf(restingBottomPadding, keyboardBottom + UCloneSpacing.sm) else restingBottomPadding
    GlassBackdropHost(
        modifier = Modifier.fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(chromeInsets.only(WindowInsetsSides.Horizontal)),
        background = {
            CompositionLocalProvider(
                LocalTopBarContentPadding provides topContentPadding,
                LocalBottomBarContentPadding provides bottomContentPadding,
            ) {
                AppScaffold(
                    destination = destination,
                    taskActive = taskActive,
                    navigationIcon = null,
                    onOpenHistory = onOpenHistory,
                    showTopBar = false,
                    contentWindowInsets = WindowInsets(0, 0, 0, 0),
                    content = content,
                )
            }
        },
        overlay = {
            CompactChromeBar(
                title = title,
                titleCollapsed = titleCollapsed,
                safeTop = safeTop,
                isTopLevel = isTopLevel,
                taskActive = taskActive,
                quickThemeTarget = quickThemeTarget,
                onToggleTheme = onToggleTheme,
                onOpenHome = { onSelect(Destination.HOME) },
                onBack = onBack,
                onOpenHistory = onOpenHistory,
                modifier = Modifier.align(Alignment.TopCenter),
            )
            if (isTopLevel) {
                FloatingTabBar(
                    destination = destination,
                    onSelect = onSelect,
                    modifier = Modifier.align(Alignment.BottomCenter),
                    windowInsets = chromeInsets.only(WindowInsetsSides.Bottom),
                )
            }
        },
    )
}

@Composable
private fun CompactChromeBar(
    title: String,
    titleCollapsed: Boolean,
    safeTop: Dp,
    isTopLevel: Boolean,
    taskActive: Boolean,
    quickThemeTarget: UCloneThemeMode,
    onToggleTheme: () -> Unit,
    onOpenHome: () -> Unit,
    onBack: () -> Unit,
    onOpenHistory: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val page = MaterialTheme.colorScheme.background
    val foreground = MaterialTheme.colorScheme.onSurface
    val primary = MaterialTheme.colorScheme.primary
    val solid = rememberReduceTransparencyEnabled()
    val scrimAlpha = animateFloatAsState(
        targetValue = if (titleCollapsed) 1f else 0f,
        animationSpec = motionSpec(UCloneMotion.effects()),
        label = "compactChromeScrim",
    )
    BoxWithConstraints(
        modifier.fillMaxWidth().height(CompactChromeHeight + safeTop),
    ) {
        val narrow = maxWidth <= 335.dp
        val gutter = if (narrow) UCloneSpacing.sm else UCloneSpacing.md
        val gap = if (narrow) UCloneSpacing.xxs else UCloneSpacing.xs
        val topFade = if (solid) Modifier.background(page) else Modifier.background(
            Brush.verticalGradient(0f to page, 0.80f to page.copy(alpha = 0.94f), 1f to page.copy(alpha = 0f)),
        )
        Box(Modifier.matchParentSize().graphicsLayer { alpha = scrimAlpha.value }.then(topFade))

        Row(
            modifier = Modifier.fillMaxSize().padding(top = safeTop).padding(horizontal = gutter)
                .testTag("uclone_top_navigation"),
            horizontalArrangement = Arrangement.spacedBy(gap),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (isTopLevel) {
                Box(Modifier.weight(1f)) {
                    CompactBrandButton(
                        label = if (titleCollapsed) title else "UClone Restore",
                        narrow = narrow,
                        onClick = onOpenHome,
                    )
                }
            } else {
                LiquidGlassSurface(
                    role = GlassRole.ToolbarControl,
                    modifier = Modifier.height(UCloneSpacing.touchTarget).testTag("uclone_back"),
                    onClick = onBack,
                    contentColor = primary,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = if (narrow) 9.dp else UCloneSpacing.sm),
                        horizontalArrangement = Arrangement.spacedBy(UCloneSpacing.xxs),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(UCloneNavIcons.Back, contentDescription = null, modifier = Modifier.size(17.dp), tint = primary)
                        Text("返回", color = primary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                    }
                }
                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    // The separate large title owns the heading until the content scrolls.
                    if (titleCollapsed) {
                        Text(
                            text = title,
                            modifier = Modifier.semantics { heading() },
                            style = CollapsedTitleStyle,
                            color = foreground,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
            if (taskActive) {
                CompactChromeAction(
                    icon = UCloneNavIcons.Tasks,
                    description = "查看当前任务",
                    tint = primary,
                    onClick = onOpenHistory,
                    indicator = true,
                )
            }
            CompactChromeAction(
                icon = if (quickThemeTarget == UCloneThemeMode.LIGHT) UCloneNavIcons.Sun else UCloneNavIcons.Moon,
                description = "切换为${quickThemeTarget.label}",
                tint = foreground,
                onClick = onToggleTheme,
                modifier = Modifier.testTag("uclone_theme_quick"),
            )
        }
    }
}

@Composable
private fun CompactBrandButton(label: String, narrow: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier.heightIn(min = UCloneSpacing.touchTarget)
            .clip(RoundedCornerShape(UCloneRadius.small))
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = "UClone Restore 首页" },
        horizontalArrangement = Arrangement.spacedBy(if (narrow) 6.dp else 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier.size(if (narrow) 29.dp else 33.dp).background(
                Brush.linearGradient(listOf(Color(0xFF4F9FFB), Color(0xFF0759C8))),
                RoundedCornerShape(10.dp),
            ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(UCloneNavIcons.Brand, contentDescription = null, tint = Color.White, modifier = Modifier.size(21.dp))
        }
        Text(
            text = label,
            modifier = Modifier.clearAndSetSemantics {},
            color = MaterialTheme.colorScheme.onSurface,
            fontSize = if (narrow) 14.sp else 16.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun CompactChromeAction(
    icon: ImageVector,
    description: String,
    tint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    indicator: Boolean = false,
) {
    LiquidGlassSurface(
        role = GlassRole.ToolbarControl,
        modifier = modifier.size(UCloneSpacing.touchTarget).semantics { contentDescription = description },
        onClick = onClick,
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp), tint = tint)
        if (indicator) {
            Box(
                Modifier.align(Alignment.TopEnd).padding(UCloneSpacing.xs).size(7.dp)
                    .background(tint, CircleShape)
                    .border(1.dp, MaterialTheme.ucloneColors.navigationSurface, CircleShape),
            )
        }
    }
}

@Composable
private fun SideShell(
    destination: Destination,
    selectedSection: Destination,
    taskActive: Boolean,
    expanded: Boolean,
    onSelect: (Destination) -> Unit,
    onBack: () -> Unit,
    onOpenHistory: () -> Unit,
    content: @Composable (Modifier) -> Unit,
) {
    Row(Modifier.fillMaxSize()) {
        SideNavigation(
            destination = selectedSection,
            expanded = expanded,
            onSelect = onSelect,
        )
        AppScaffold(
            destination = destination,
            taskActive = taskActive,
            modifier = Modifier.weight(1f),
            navigationIcon = if (destination in topLevelDestinations) null else {
                {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                    }
                }
            },
            onOpenHistory = onOpenHistory,
            showTopBar = destination !in topLevelDestinations,
            content = content,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AppScaffold(
    destination: Destination,
    taskActive: Boolean,
    modifier: Modifier = Modifier,
    navigationIcon: (@Composable () -> Unit)?,
    onOpenHistory: () -> Unit,
    showTopBar: Boolean = true,
    contentWindowInsets: WindowInsets = ScaffoldDefaults.contentWindowInsets,
    content: @Composable (Modifier) -> Unit,
) {
    Scaffold(
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = contentWindowInsets,
        topBar = {
            if (showTopBar) {
                TopAppBar(
                    title = {
                        Text(
                            destination.label,
                            style = CollapsedTitleStyle,
                        )
                    },
                    navigationIcon = { navigationIcon?.invoke() },
                    actions = {
                        if (taskActive) {
                            Surface(
                                onClick = onOpenHistory,
                                modifier = Modifier.size(48.dp).padding(4.dp),
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.primaryContainer,
                                contentColor = MaterialTheme.colorScheme.primary,
                            ) {
                                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    Icon(
                                        Icons.Default.PendingActions,
                                        contentDescription = "查看当前任务",
                                        modifier = Modifier.size(21.dp),
                                    )
                                }
                            }
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background,
                        scrolledContainerColor = MaterialTheme.colorScheme.background,
                    ),
                )
            }
        },
    ) { padding ->
        content(Modifier.fillMaxSize().padding(padding))
    }
}

// Fixed chrome geometry; the selection only stretches while a finger is dragging it.
private val CompactChromeHeight = 64.dp
private val FloatingTabBarHeight = 64.dp
private val FloatingTabBarMaxWidth = 430.dp
private val FloatingTabBarBottomGap = UCloneSpacing.sm
private val FloatingTabLensHeight = 56.dp
private val FloatingTabInset = UCloneSpacing.xxs
private val FloatingTabLensGap = 2.dp

@Composable
internal fun FloatingTabBar(
    destination: Destination,
    onSelect: (Destination) -> Unit,
    modifier: Modifier = Modifier,
    windowInsets: WindowInsets = WindowInsets.navigationBars,
) {
    val lastIndex = topLevelDestinations.lastIndex
    val selectedIndex = topLevelDestinations.indexOfFirst(destination::belongsTo).coerceAtLeast(0)
    val palette = glassTabPalette()
    val reduceMotion = rememberReduceMotionEnabled()
    val haptic = rememberHaptics()
    val selectTab: (Int) -> Unit = { index ->
        if (index != selectedIndex) haptic(UCloneHaptic.SegmentTick)
        onSelect(topLevelDestinations[index])
    }
    val latestSelectTab by rememberUpdatedState(selectTab)
    val latestSelectedIndex by rememberUpdatedState(selectedIndex)

    val settledPosition = remember { Animatable(selectedIndex.toFloat(), visibilityThreshold = 0.001f) }
    var isDragging by remember { mutableStateOf(false) }
    var fingerPosition by remember { mutableFloatStateOf(Float.NaN) }
    var settleRevision by remember { mutableIntStateOf(0) }
    fun finishDrag() {
        if (isDragging) {
            isDragging = false
            // Even a start and finish delivered in the same frame must settle back to a slot.
            settleRevision += 1
        }
    }
    val liftProgress = animateFloatAsState(
        targetValue = if (isDragging && !reduceMotion) 1f else 0f,
        animationSpec = if (isDragging) UCloneMotion.pressIn() else UCloneMotion.effects(),
        label = "bottomNavigationLensLift",
    )
    val largeText = useStackedLayoutForLargeText()
    val readingInset = if (largeText) UCloneSpacing.xxs else 6.dp
    val readingSideInset = if (largeText) UCloneSpacing.xxs else 7.dp
    LaunchedEffect(selectedIndex, isDragging, settleRevision, reduceMotion) {
        if (isDragging) return@LaunchedEffect
        // Hand the finger's last position to the spring before returning to the selected slot.
        if (!fingerPosition.isNaN()) {
            settledPosition.snapTo(fingerPosition)
            fingerPosition = Float.NaN
        }
        if (reduceMotion) settledPosition.snapTo(selectedIndex.toFloat())
        else settledPosition.animateTo(selectedIndex.toFloat(), UCloneMotion.spatial())
    }

    BoxWithConstraints(
        modifier = modifier
            .widthIn(max = FloatingTabBarMaxWidth + UCloneSpacing.sm * 2)
            .fillMaxWidth()
            .windowInsetsPadding(windowInsets)
            .padding(start = UCloneSpacing.sm, end = UCloneSpacing.sm, bottom = FloatingTabBarBottomGap),
    ) {
        val itemWidth = (maxWidth - FloatingTabInset * 2).coerceAtLeast(0.dp) / topLevelDestinations.size
        val (itemWidthPx, insetPx) = with(LocalDensity.current) {
            itemWidth.toPx() to FloatingTabInset.toPx()
        }
        val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
        fun lensPosition(): Float = (if (fingerPosition.isNaN()) settledPosition.value else fingerPosition)
            .coerceIn(0f, lastIndex.toFloat())

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(FloatingTabBarHeight)
                .testTag("uclone_bottom_navigation")
                .pointerInput(itemWidthPx, insetPx, rtl) {
                    if (itemWidthPx <= 0f) return@pointerInput
                    // The parent claims only horizontal motion beyond touch slop. A simple tap
                    // stays with the child selectable (including its role and accessibility action).
                    try {
                        detectHorizontalDragGestures(
                            onDragStart = { isDragging = true },
                            onDragCancel = ::finishDrag,
                            onDragEnd = {
                                val index = lensPosition().roundToInt()
                                finishDrag()
                                if (index != latestSelectedIndex) latestSelectTab(index)
                            },
                            onHorizontalDrag = { change, _ ->
                                val x = if (rtl) size.width - change.position.x else change.position.x
                                fingerPosition = ((x - insetPx) / itemWidthPx - 0.5f)
                                    .coerceIn(0f, lastIndex.toFloat())
                            },
                        )
                    } finally {
                        finishDrag()
                    }
                },
        ) {
            LiquidGlassSurface(role = GlassRole.BottomNavigation, modifier = Modifier.fillMaxSize()) {}
            // Stable reading area, separate from the exposed, refracting rim of the 64dp capsule.
            Box(
                Modifier
                    .align(Alignment.Center)
                    .padding(horizontal = readingSideInset)
                    .fillMaxWidth()
                    .height(FloatingTabBarHeight - readingInset * 2)
                    .background(palette.readingSurface, GlassCapsuleShape),
            )
            if (itemWidth > FloatingTabLensGap * 2) {
                val lift = { if (reduceMotion) 0f else liftProgress.value.coerceIn(0f, 1f) }
                LiquidSelectionLens(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .offset {
                            val x = insetPx + FloatingTabLensGap.toPx() + itemWidthPx * lensPosition()
                            IntOffset(x.roundToInt(), 0)
                        }
                        .width(itemWidth - FloatingTabLensGap * 2)
                        .height(FloatingTabLensHeight)
                        .testTag("uclone_bottom_navigation_lens"),
                    ink = palette.selectionInk,
                    lift = lift,
                    deform = {
                        val position = lensPosition()
                        val inBetween = 2f * abs(position - position.roundToInt())
                        val progress = lift()
                        scaleX = 1f + progress * (0.10f + 0.10f * inBetween)
                        scaleY = 1f + progress * (0.06f - 0.16f * inBetween)
                    },
                )
            }
            Row(
                modifier = Modifier.fillMaxSize().padding(horizontal = FloatingTabInset).selectableGroup(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                topLevelDestinations.forEachIndexed { index, item ->
                    FloatingTabItem(
                        item = item,
                        selected = index == selectedIndex,
                        palette = palette,
                        onClick = { selectTab(index) },
                    )
                }
            }
        }
    }
}

@Composable
private fun RowScope.FloatingTabItem(
    item: Destination,
    selected: Boolean,
    palette: GlassTabPalette,
    onClick: () -> Unit,
) {
    val largeText = useStackedLayoutForLargeText()
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val focused by interactionSource.collectIsFocusedAsState()
    val reduceMotion = rememberReduceMotionEnabled()
    val contentScale by animateFloatAsState(
        targetValue = if (pressed && !reduceMotion) UCloneMotion.PressedScale else 1f,
        animationSpec = when {
            reduceMotion -> snap()
            pressed -> UCloneMotion.pressIn()
            else -> UCloneMotion.pressRelease()
        },
        label = "bottomNavigationItemPressScale",
    )
    val contentColor by animateColorAsState(
        targetValue = if (selected) palette.selectedForeground else palette.unselectedForeground,
        animationSpec = motionSpec(UCloneMotion.effects()),
        label = "bottomNavigationItemColor",
    )
    Box(
        modifier = Modifier
            .weight(1f)
            .fillMaxHeight()
            .testTag("uclone_nav_${item.name}")
            .selectable(
                selected = selected,
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
                role = Role.Tab,
            ),
        contentAlignment = Alignment.Center,
    ) {
        if (focused) {
            Box(
                Modifier.matchParentSize().padding(horizontal = 2.dp, vertical = 4.dp)
                    .border(1.dp, palette.selectedForeground, CircleShape),
            )
        }
        Column(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = contentScale
                    scaleY = contentScale
                }
                .padding(vertical = if (largeText) 4.dp else 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Icon(
                item.dockIcon!!,
                contentDescription = null,
                modifier = Modifier.size(if (largeText) 21.dp else 23.dp),
                tint = contentColor,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                item.label,
                color = contentColor,
                fontSize = 11.sp,
                lineHeight = 13.sp,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun SideNavigation(
    destination: Destination,
    expanded: Boolean,
    onSelect: (Destination) -> Unit,
) {
    Surface(
        modifier = Modifier.width(if (expanded) 248.dp else 92.dp).fillMaxSize(),
        color = MaterialTheme.ucloneColors.navigationSurface,
        border = BorderStroke(0.5.dp, MaterialTheme.ucloneColors.separator),
    ) {
        Column(
            Modifier.padding(horizontal = if (expanded) 14.dp else 8.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = if (expanded) 8.dp else 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                UCloneBrandIcon(size = 40.dp)
                if (expanded) {
                    Column {
                        Text("UClone Restore", style = MaterialTheme.typography.titleMedium)
                        Text("数据控制台", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            topLevelDestinations.forEach { item ->
                SideNavigationItem(
                    item = item,
                    expanded = expanded,
                    selected = destination.belongsTo(item),
                    onClick = { onSelect(item) },
                )
            }
        }
    }
}

@Composable
private fun SideNavigationItem(
    item: Destination,
    expanded: Boolean,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().heightIn(min = UCloneSpacing.rowMinHeight),
        shape = RoundedCornerShape(UCloneRadius.row),
        color = if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
        contentColor = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
    ) {
        if (expanded) {
            Row(
                Modifier.padding(horizontal = UCloneSpacing.md, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Icon(item.icon!!, contentDescription = null, modifier = Modifier.size(22.dp))
                Text(item.label, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
            }
        } else {
            Column(
                Modifier.padding(vertical = 7.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Icon(item.icon!!, contentDescription = null, modifier = Modifier.size(22.dp))
                Text(item.label, fontSize = 11.sp, lineHeight = 13.sp, maxLines = 1)
            }
        }
    }
}

internal fun Destination.belongsTo(topLevel: Destination): Boolean = when (this) {
    Destination.DETAIL -> topLevel == Destination.APPS
    Destination.DATA_DETAIL -> topLevel == Destination.DATA
    Destination.DIAGNOSTICS -> topLevel == Destination.SETTINGS
    else -> this == topLevel
}

internal fun navigationBackTarget(
    destination: Destination,
    previousTopLevelDestination: Destination,
    dataDetailOrigin: Destination = Destination.DATA,
    diagnosticsOrigin: Destination = Destination.SETTINGS,
): Destination = when (destination) {
    Destination.DATA_DETAIL -> dataDetailOrigin
    Destination.DIAGNOSTICS -> diagnosticsOrigin
    else -> previousTopLevelDestination
}

@Composable
private fun DestinationContent(
    destination: Destination,
    state: UiState,
    viewModel: UCloneViewModel,
    modifier: Modifier,
    appearance: UCloneAppearance,
    onAppearanceChange: (UCloneAppearance) -> Unit,
    openAppDetail: () -> Unit,
    openBackupDetail: (BackupBrowserEntry, Destination) -> Unit,
    openDiagnostics: () -> Unit,
    openApps: () -> Unit,
    openSettings: () -> Unit,
    openDataCategory: (BackupBrowseCategory) -> Unit,
    onOpenHistory: () -> Unit,
    openRecentTask: (Long) -> Unit,
    onBackToBackups: () -> Unit,
    dataCategory: BackupBrowseCategory,
    onDataCategoryChange: (BackupBrowseCategory) -> Unit,
    dataDetailPackage: String?,
    dataDetailRef: BackupRef?,
    historyEntryId: Long?,
    showInlineTaskShortcut: Boolean,
    titleCollapseState: (Destination) -> MutableState<Boolean>,
) {
    val reduceMotion = rememberReduceMotionEnabled()
    val offsetPx = with(LocalDensity.current) { UCloneMotion.pageOffset.roundToPx() }
    AnimatedContent(
        targetState = destination,
        modifier = modifier,
        transitionSpec = {
            val forward = when {
                targetState !in topLevelDestinations && initialState in topLevelDestinations -> true
                targetState in topLevelDestinations && initialState !in topLevelDestinations -> false
                else -> topLevelDestinations.indexOf(targetState) >= topLevelDestinations.indexOf(initialState)
            }
            sharedAxisTransition(forward, offsetPx, reduceMotion)
        },
        label = "destination",
    ) { target ->
        CompositionLocalProvider(
            LocalTitleCollapsed provides titleCollapseState(target),
            LocalEnterStagger provides rememberEnterStagger(target.name),
        ) {
            val pageModifier = Modifier.fillMaxSize()
            when (target) {
                Destination.HOME -> HomeScreen(
                    state, viewModel, pageModifier, openAppDetail, onOpenHistory,
                    onOpenDiagnostics = openDiagnostics,
                    onOpenApps = openApps,
                    onOpenBackupCategory = openDataCategory,
                    onOpenRecentTask = openRecentTask,
                    showInlineTaskShortcut = showInlineTaskShortcut,
                )
                Destination.APPS -> AppListScreen(state, viewModel, pageModifier, openAppDetail, onOpenHistory, showInlineTaskShortcut)
                Destination.DATA -> DataScreen(
                    state = state,
                    modifier = pageModifier,
                    selectedCategory = dataCategory,
                    onSelectCategory = onDataCategoryChange,
                    onOpenBackup = { openBackupDetail(it, Destination.DATA) },
                    onOpenApps = openApps,
                )
                Destination.HISTORY -> HistoryScreen(state, viewModel, pageModifier, initialTaskId = historyEntryId)
                Destination.SETTINGS -> SettingsScreen(
                    state, viewModel, pageModifier, openDiagnostics,
                    appearance = appearance,
                    onAppearanceChange = onAppearanceChange,
                )
                Destination.DIAGNOSTICS -> DiagnosticsScreen(state, viewModel, pageModifier)
                Destination.DETAIL -> AppDetailScreen(
                    state, viewModel, pageModifier,
                    onOpenSettings = openSettings,
                    onOpenBackup = { openBackupDetail(it, Destination.DETAIL) },
                )
                Destination.DATA_DETAIL -> DataBackupDetailScreen(
                    state = state,
                    viewModel = viewModel,
                    modifier = pageModifier,
                    packageName = dataDetailPackage,
                    ref = dataDetailRef,
                    onBackToBackups = onBackToBackups,
                )
            }
        }
    }
}
