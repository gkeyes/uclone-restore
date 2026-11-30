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
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.uclone.restore.launcher.LauncherShortcutRequest
import kotlin.math.abs
import kotlin.math.roundToInt

internal enum class Destination(val label: String, val icon: ImageVector?) {
    HOME("首页", Icons.Default.Home),
    APPS("App", Icons.Default.Apps),
    DATA("数据", Icons.Default.Assessment),
    HISTORY("历史", Icons.Default.History),
    SETTINGS("设置", Icons.Default.Settings),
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
    var destination by rememberSaveable { mutableStateOf(Destination.HOME) }
    var previousTopLevelDestination by rememberSaveable { mutableStateOf(Destination.HOME) }
    var dataDetailPackage by rememberSaveable { mutableStateOf<String?>(null) }
    var dataDetailRollbackId by rememberSaveable { mutableStateOf<String?>(null) }
    val lifecycleOwner = LocalLifecycleOwner.current
    val titleCollapseStates = remember { TitleCollapseStates() }
    val titleCollapsed = titleCollapseStates[destination]
    val appearance = rememberUCloneAppearance()

    UCloneTheme(appearance = appearance.value) {
        DisposableEffect(lifecycleOwner, viewModel) {
            val observer = LifecycleEventObserver { _, event ->
                if (event == Lifecycle.Event.ON_RESUME) viewModel.refreshTaskHistory()
            }
            lifecycleOwner.lifecycle.addObserver(observer)
            onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
        }
        LaunchedEffect(launcherShortcutRequest) {
            launcherShortcutRequest?.let { request ->
                previousTopLevelDestination = Destination.HOME
                destination = Destination.HOME
                viewModel.handleLauncherFavoriteShortcut(request.packageName)
                onLauncherShortcutHandled()
            }
        }

        val navigateBack = {
            destination = navigationBackTarget(destination, previousTopLevelDestination)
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
                    openActiveBackup = {
                        dataDetailPackage = it
                        dataDetailRollbackId = null
                        destination = Destination.DATA_DETAIL
                    },
                    openPassiveBackup = {
                        dataDetailPackage = it.packageName
                        dataDetailRollbackId = it.rollbackId
                        destination = Destination.DATA_DETAIL
                    },
                    openDiagnostics = {
                        previousTopLevelDestination = Destination.SETTINGS
                        destination = Destination.DIAGNOSTICS
                    },
                    onOpenHistory = openHistory,
                    dataDetailPackage = dataDetailPackage,
                    dataDetailRollbackId = dataDetailRollbackId,
                    titleCollapseState = { target -> titleCollapseStates[target] },
                )
            }

            when (layout) {
                NavigationLayout.COMPACT -> CompactShell(
                    destination = destination,
                    title = when (destination) {
                        Destination.HOME -> "UClone"
                        Destination.DETAIL -> state.selectedApp?.label ?: destination.label
                        Destination.DATA_DETAIL -> dataDetailPackage
                            ?.let { packageName -> state.apps.firstOrNull { it.packageName == packageName }?.label }
                            ?: destination.label
                        else -> destination.label
                    },
                    taskActive = state.currentTask.task != null,
                    titleCollapsed = titleCollapsed.value,
                    onSelect = selectDestination,
                    onBack = navigateBack,
                    onOpenHistory = openHistory,
                    content = content,
                )
                NavigationLayout.MEDIUM -> SideShell(
                    destination = destination,
                    taskActive = state.currentTask.task != null,
                    expanded = false,
                    onSelect = selectDestination,
                    onBack = navigateBack,
                    onOpenHistory = openHistory,
                    content = content,
                )
                NavigationLayout.EXPANDED -> SideShell(
                    destination = destination,
                    taskActive = state.currentTask.task != null,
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
    onSelect: (Destination) -> Unit,
    onBack: () -> Unit,
    onOpenHistory: () -> Unit,
    content: @Composable (Modifier) -> Unit,
) {
    val topContentPadding = WindowInsets.statusBars
        .asPaddingValues()
        .calculateTopPadding() + if (destination in topLevelDestinations) 12.dp else 68.dp
    val bottomContentPadding = if (destination in topLevelDestinations) {
        WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() +
            FloatingTabBarHeight + UCloneSpacing.xs + UCloneSpacing.sm
    } else {
        WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + 16.dp
    }
    GlassBackdropHost(
        modifier = Modifier.fillMaxSize(),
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
                    content = content,
                )
            }
        },
        overlay = {
            if (destination in topLevelDestinations) {
                CompactTitleBar(
                    title = title,
                    collapsed = titleCollapsed,
                    modifier = Modifier.align(Alignment.TopCenter),
                )
            }
            if (destination !in topLevelDestinations) {
                FloatingTopBar(
                    title = title,
                    titleVisible = titleCollapsed,
                    taskActive = taskActive,
                    onBack = onBack,
                    onOpenHistory = onOpenHistory,
                    modifier = Modifier.align(Alignment.TopCenter),
                )
            }
            if (destination in topLevelDestinations) {
                FloatingTabBar(
                    destination = destination,
                    onSelect = onSelect,
                    modifier = Modifier.align(Alignment.BottomCenter),
                )
            }
        },
    )
}

@Composable
private fun FloatingTopBar(
    title: String,
    titleVisible: Boolean,
    taskActive: Boolean,
    onBack: (() -> Unit)?,
    onOpenHistory: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(start = 12.dp, top = 8.dp, end = 12.dp),
    ) {
        LiquidGlassSurface(
            role = GlassRole.Navigation,
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .testTag("uclone_top_navigation"),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (onBack != null) {
                    IconButton(onClick = onBack, modifier = Modifier.size(48.dp)) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "返回",
                            modifier = Modifier.size(21.dp),
                        )
                    }
                } else {
                    UCloneBrandIcon(size = 36.dp)
                    Spacer(Modifier.width(10.dp))
                }
                // The large title lives in the content; this 17sp title fades in once it scrolls away.
                val titleAlpha by animateFloatAsState(
                    targetValue = if (titleVisible) 1f else 0f,
                    animationSpec = motionSpec(UCloneMotion.effects()),
                    label = "floatingTitle",
                )
                Text(
                    text = title,
                    modifier = Modifier
                        .weight(1f)
                        .graphicsLayer { alpha = titleAlpha },
                    style = CollapsedTitleStyle,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (taskActive) {
                    IconButton(
                        onClick = onOpenHistory,
                        modifier = Modifier.size(48.dp),
                    ) {
                        Icon(
                            Icons.Default.PendingActions,
                            contentDescription = "查看当前任务",
                            modifier = Modifier.size(21.dp),
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SideShell(
    destination: Destination,
    taskActive: Boolean,
    expanded: Boolean,
    onSelect: (Destination) -> Unit,
    onBack: () -> Unit,
    onOpenHistory: () -> Unit,
    content: @Composable (Modifier) -> Unit,
) {
    Row(Modifier.fillMaxSize()) {
        SideNavigation(
            destination = destination,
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
    content: @Composable (Modifier) -> Unit,
) {
    Scaffold(
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.background,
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
private val FloatingTabBarHeight = 64.dp
private val FloatingTabLensHeight = 56.dp
private val FloatingTabInset = UCloneSpacing.xxs
private val FloatingTabLensGap = 2.dp

@Composable
internal fun FloatingTabBar(
    destination: Destination,
    onSelect: (Destination) -> Unit,
    modifier: Modifier = Modifier,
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
    val readingInset = if (useStackedLayoutForLargeText()) UCloneSpacing.xxs else UCloneSpacing.xs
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
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(start = UCloneSpacing.sm, end = UCloneSpacing.sm, bottom = UCloneSpacing.xs),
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
                    .padding(horizontal = readingInset)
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
                item.icon!!,
                contentDescription = null,
                modifier = Modifier.size(if (largeText) 21.dp else 24.dp),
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
): Destination = when (destination) {
    Destination.DATA_DETAIL -> Destination.DATA
    Destination.DIAGNOSTICS -> Destination.SETTINGS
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
    openActiveBackup: (String) -> Unit,
    openPassiveBackup: (com.uclone.restore.model.RestoreBackupEntry) -> Unit,
    openDiagnostics: () -> Unit,
    onOpenHistory: () -> Unit,
    dataDetailPackage: String?,
    dataDetailRollbackId: String?,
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
                )
                Destination.APPS -> AppListScreen(state, viewModel, pageModifier, openAppDetail, onOpenHistory)
                Destination.DATA -> DataScreen(
                    state = state,
                    viewModel = viewModel,
                    modifier = pageModifier,
                    openActiveBackup = openActiveBackup,
                    openPassiveBackup = openPassiveBackup,
                    onOpenHistory = onOpenHistory,
                )
                Destination.HISTORY -> HistoryScreen(state, viewModel, pageModifier)
                Destination.SETTINGS -> SettingsScreen(
                    state, viewModel, pageModifier, openDiagnostics, onOpenHistory,
                    appearance = appearance,
                    onAppearanceChange = onAppearanceChange,
                )
                Destination.DIAGNOSTICS -> DiagnosticsScreen(state, viewModel, pageModifier)
                Destination.DETAIL -> AppDetailScreen(state, viewModel, pageModifier)
                Destination.DATA_DETAIL -> DataBackupDetailScreen(
                    state = state,
                    viewModel = viewModel,
                    modifier = pageModifier,
                    packageName = dataDetailPackage,
                    rollbackId = dataDetailRollbackId,
                )
            }
        }
    }
}
