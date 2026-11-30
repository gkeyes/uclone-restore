package com.uclone.restore.ui

import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.uclone.restore.model.BackupEntry
import com.uclone.restore.model.BackupKind
import com.uclone.restore.model.BackupRef
import com.uclone.restore.model.PassiveBackupStateKind
import com.uclone.restore.model.TaskProgress
import com.uclone.restore.model.TaskRecord
import com.uclone.restore.model.TaskStage
import com.uclone.restore.model.TaskStatus
import com.uclone.restore.model.TaskType
import com.uclone.restore.model.WorkspaceOwnershipReport
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import kotlin.math.abs
import kotlin.math.roundToInt

class UiComponentContractTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun topLevelHeaderUsesLauncherIconAndKeepsTaskActionAccessible() {
        var taskActionClicks = 0
        composeRule.setContent {
            UCloneTheme {
                TopLevelHeader(
                    title = "UClone",
                    description = "系统状态与常用 App",
                    taskActive = true,
                    onOpenHistory = { taskActionClicks += 1 },
                )
            }
        }

        composeRule.onNodeWithTag("uclone_top_level_header").assertExists()
        composeRule.onNodeWithTag("uclone_brand_icon").assertExists()
        composeRule.onNodeWithContentDescription("UClone 桌面图标").assertExists()
        composeRule.onNodeWithText("C").assertDoesNotExist()
        val brandImage = composeRule.onNodeWithTag("uclone_brand_icon").captureToImage()
        assertTrue("launcher bitmap must contain real image detail", distinctSampledColorCount(brandImage) > 8)
        composeRule.onNodeWithText("UClone").assertExists()
        composeRule.onNodeWithText("系统状态与常用 App").assertExists()
        composeRule.onNodeWithContentDescription("查看当前任务")
            .assertHasClickAction()
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        composeRule.runOnIdle { assertEquals(1, taskActionClicks) }
    }

    @Test
    fun topLevelHeaderScrollsAwayWithTopLevelContent() {
        lateinit var scrollState: LazyListState
        composeRule.setContent {
            UCloneTheme {
                scrollState = rememberLazyListState()
                ScrollableTopLevelContent(
                    modifier = Modifier
                        .width(360.dp)
                        .height(240.dp)
                        .testTag("top_level_scroll_content"),
                    contentPadding = PaddingValues(),
                    state = scrollState,
                    header = {
                        TopLevelHeader(
                            title = "历史",
                            description = "已接受的业务任务与执行结果",
                        )
                    },
                ) {
                    items(20) { index ->
                        Text(
                            "任务 $index",
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(56.dp),
                        )
                    }
                }
            }
        }

        composeRule.onNodeWithTag("uclone_top_level_header").assertExists()
        composeRule.onNodeWithTag("top_level_scroll_content").performTouchInput { swipeUp() }
        composeRule.runOnIdle {
            assertTrue(
                "top-level header must scroll inside its content list",
                scrollState.firstVisibleItemIndex > 0 || scrollState.firstVisibleItemScrollOffset > 0,
            )
            assertTrue(
                "top-level header must not remain visible after the list scrolls",
                scrollState.layoutInfo.visibleItemsInfo.none { it.key == "top_level_header" },
            )
        }
    }

    @Test
    fun responsiveRowsStackAtOnePointThreeFontScale() {
        assertResponsiveRowsStack(fontScale = 1.3f)
    }

    @Test
    fun responsiveRowsRemainStackedAtTwoPointZeroFontScale() {
        assertResponsiveRowsStack(fontScale = 2f)
    }

    @Test
    fun bottomNavigationExposesFiveTabsAndSelectedState() {
        composeRule.setContent {
            UCloneTheme {
                var destination by remember { mutableStateOf(Destination.HOME) }
                Box(Modifier.width(390.dp).height(128.dp)) {
                    FloatingTabBar(
                        destination = destination,
                        onSelect = { destination = it },
                    )
                }
            }
        }

        composeRule.onNodeWithTag("uclone_bottom_navigation").assertHeightIsEqualTo(64.dp)
        composeRule.onNodeWithTag("uclone_bottom_navigation_lens").assertHeightIsEqualTo(56.dp)
        topLevelDestinations.forEach { destination ->
            composeRule.onNodeWithTag("uclone_nav_${destination.name}")
                .assertHasClickAction()
                .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab))
                .assertHeightIsAtLeast(48.dp)
        }
        composeRule.onNodeWithTag("uclone_nav_HOME").assertIsSelected()
        composeRule.onNodeWithTag("uclone_nav_DIAGNOSTICS").assertDoesNotExist()
        composeRule.onNodeWithTag("uclone_nav_APPS").performClick().assertIsSelected()
    }

    @Test
    fun bottomNavigationKeepsAllLabelsInsideAtTwoPointZeroFontScale() {
        composeRule.setContent {
            UCloneTheme {
                val deviceDensity = LocalDensity.current
                CompositionLocalProvider(
                    LocalDensity provides Density(
                        density = deviceDensity.density,
                        fontScale = 2f,
                    ),
                ) {
                    Box(Modifier.width(390.dp).height(128.dp)) {
                        FloatingTabBar(
                            destination = Destination.HOME,
                            onSelect = {},
                        )
                    }
                }
            }
        }

        val bar = composeRule.onNodeWithTag("uclone_bottom_navigation")
            .assertHeightIsEqualTo(64.dp)
            .fetchSemanticsNode()
            .boundsInRoot
        topLevelDestinations.forEach { destination ->
            val label = composeRule
                .onNodeWithText(destination.label, useUnmergedTree = true)
                .fetchSemanticsNode()
                .boundsInRoot
            assertTrue("${destination.label} must remain inside the 64dp bar", label.top >= bar.top && label.bottom <= bar.bottom)
            composeRule.onNodeWithTag("uclone_nav_${destination.name}")
                .assertHasClickAction()
                .assertHeightIsAtLeast(48.dp)
        }
    }

    @Test
    fun bottomNavigationDragMovesBeforeReleaseAndSnapsToTheNearestTab() {
        val selections = mutableListOf<Destination>()
        showSelectableTabBar(LayoutDirection.Ltr) { selections += it }
        val bar = composeRule.onNodeWithTag("uclone_bottom_navigation")
        val lens = composeRule.onNodeWithTag("uclone_bottom_navigation_lens")
        val bounds = bar.fetchSemanticsNode().boundsInRoot
        val home = tabBounds(Destination.HOME).center.x
        val data = tabBounds(Destination.DATA).center.x
        val history = tabBounds(Destination.HISTORY).center.x
        // Release between two items, close to History but not at its centre.
        val releaseX = data + 0.68f * (history - data)

        bar.performTouchInput {
            down(Offset(home - bounds.left, centerY))
            moveTo(Offset(releaseX - bounds.left, centerY))
        }
        assertTrue(abs(lens.fetchSemanticsNode().boundsInRoot.center.x - releaseX) < 3f)
        composeRule.onNodeWithTag("uclone_nav_HOME").assertIsSelected()
        composeRule.runOnIdle { assertTrue(selections.isEmpty()) }

        bar.performTouchInput { up() }
        composeRule.onNodeWithTag("uclone_nav_HISTORY").assertIsSelected()
        lens.assertHeightIsEqualTo(56.dp)
        assertTrue(abs(lens.fetchSemanticsNode().boundsInRoot.center.x - history) < 3f)
        composeRule.runOnIdle { assertEquals(listOf(Destination.HISTORY), selections) }

        // A batched drag that stays within the selected slot must still re-centre the lens.
        bar.performTouchInput {
            down(Offset(history - bounds.left, centerY))
            moveTo(Offset(history - bounds.left + 0.38f * (history - data), centerY))
            up()
        }
        assertTrue(abs(lens.fetchSemanticsNode().boundsInRoot.center.x - history) < 3f)
        composeRule.runOnIdle { assertEquals(listOf(Destination.HISTORY), selections) }
    }

    @Test
    fun cancellingRightToLeftDragRestoresSelectionAndKeepsPhysicalTapsWorking() {
        val selections = mutableListOf<Destination>()
        showSelectableTabBar(LayoutDirection.Rtl) { selections += it }
        val bar = composeRule.onNodeWithTag("uclone_bottom_navigation")
        val lens = composeRule.onNodeWithTag("uclone_bottom_navigation_lens")
        val bounds = bar.fetchSemanticsNode().boundsInRoot
        val home = tabBounds(Destination.HOME).center.x
        val settings = tabBounds(Destination.SETTINGS).center.x
        assertTrue(home > settings)

        bar.performTouchInput {
            down(Offset(home - bounds.left, centerY))
            moveTo(Offset(settings - bounds.left, centerY))
        }
        assertTrue(abs(lens.fetchSemanticsNode().boundsInRoot.center.x - settings) < 3f)
        bar.performTouchInput { cancel() }
        composeRule.onNodeWithTag("uclone_nav_HOME").assertIsSelected()
        assertTrue(abs(lens.fetchSemanticsNode().boundsInRoot.center.x - home) < 3f)
        composeRule.runOnIdle { assertTrue(selections.isEmpty()) }

        composeRule.onNodeWithTag("uclone_nav_SETTINGS").performTouchInput { click() }
        composeRule.onNodeWithTag("uclone_nav_SETTINGS").assertIsSelected()
        composeRule.runOnIdle { assertEquals(listOf(Destination.SETTINGS), selections) }
    }

    @Test
    fun opticalNavigationRendersAsSiblingOfCapturedContent() {
        val invertBackdrop = mutableStateOf(false)
        composeRule.setContent {
            BottomNavigationBackdropFixture(invertBackdrop.value, UCloneAppearance(mode = UCloneThemeMode.LIGHT))
        }

        val bar = composeRule.onNodeWithTag("uclone_bottom_navigation")
            .assertHeightIsEqualTo(64.dp)
            .fetchSemanticsNode()
        val samplePoints = navigationSamplePoints(bar)
        val before = takeBackdropFrame(inverted = false, solid = false)
        composeRule.runOnIdle { invertBackdrop.value = true }
        val after = takeBackdropFrame(inverted = true, solid = false)
        val changedGlassSamples = samplePoints.count { (x, y) -> before.pixelAt(x, y) != after.pixelAt(x, y) }
        assertTrue(
            "glass pixels must respond to the captured background",
            changedGlassSamples >= samplePoints.size / 2,
        )
        val barPosition = bar.positionInRoot
        val barSize = bar.size
        assertTrue(
            "glass surface must render sampled background detail",
            distinctSampledColorCount(
                image = after,
                left = barPosition.x.roundToInt(),
                top = barPosition.y.roundToInt(),
                right = (barPosition.x + barSize.width).roundToInt(),
                bottom = (barPosition.y + barSize.height).roundToInt(),
            ) > 8,
        )
        val rimY = (barPosition.y + barSize.height * 0.08f).roundToInt()
        val rimStart = (barPosition.x + barSize.width * 0.25f).roundToInt()
        val rimEnd = (barPosition.x + barSize.width * 0.75f).roundToInt()
        assertTrue(
            "a two-colour backdrop must be optically filtered in the rim, not just seen through a tint",
            (rimStart until rimEnd).map { x -> after.pixelAt(x, rimY) }.toSet().size > 2,
        )
    }

    @Test
    fun clearGlassCarriesVisibleBackdropColourThroughBodyAndSelectedLens() {
        val invertBackdrop = mutableStateOf(false)
        composeRule.setContent {
            BottomNavigationBackdropFixture(
                invertBackdrop.value,
                UCloneAppearance(mode = UCloneThemeMode.LIGHT),
                broadSwatches = true,
            )
        }
        val bar = composeRule.onNodeWithTag("uclone_bottom_navigation").fetchSemanticsNode()
        val lens = composeRule.onNodeWithTag("uclone_bottom_navigation_lens").fetchSemanticsNode()
        val before = takeBackdropFrame(inverted = false, solid = false)
        composeRule.runOnIdle { invertBackdrop.value = true }
        val after = takeBackdropFrame(inverted = true, solid = false)
        // Measure well inside the rounded shell and off the icon/label column so that neither
        // the rim alone nor foreground pixels can make an opaque middle pass this contract.
        val body = listOf(0.27f, 0.43f, 0.57f, 0.73f).map { bar.interiorSample(it, 0.50f) }
        val selected = listOf(0.24f, 0.76f).map { lens.interiorSample(it, 0.47f) }
        fun changed(points: List<Pair<Int, Int>>): List<Int> = points.map { (x, y) ->
            val a = before.pixelAt(x, y)
            val b = after.pixelAt(x, y)
            listOf(0, 8, 16).maxOf { shift -> abs(((a shr shift) and 255) - ((b shr shift) and 255)) }
        }
        val bodyDelta = changed(body)
        val selectedDelta = changed(selected)
        assertTrue("glass centre must carry a visible backdrop change, deltas=$bodyDelta", bodyDelta.all { it >= 18 })
        assertTrue("selected lens must not paint over the glass, deltas=$selectedDelta", selectedDelta.all { it >= 18 })
        before.recycle()
        after.recycle()
    }

    @Test
    fun reducingTransparencyStopsBackgroundSamplingWithoutChangingNavigationGeometry() {
        val invertBackdrop = mutableStateOf(false)
        val reduceTransparency = mutableStateOf(false)
        composeRule.setContent {
            BottomNavigationBackdropFixture(
                invertBackdrop.value,
                UCloneAppearance(UCloneThemeMode.DARK, reduceTransparency = reduceTransparency.value),
            )
        }

        val bar = composeRule.onNodeWithTag("uclone_bottom_navigation").assertHeightIsEqualTo(64.dp)
        val lens = composeRule.onNodeWithTag("uclone_bottom_navigation_lens").assertHeightIsEqualTo(56.dp)
        val glassBarBounds = bar.fetchSemanticsNode().boundsInRoot
        val glassLensBounds = lens.fetchSemanticsNode().boundsInRoot
        composeRule.runOnIdle { reduceTransparency.value = true }
        val solidBar = bar.fetchSemanticsNode()
        assertEquals(glassBarBounds, solidBar.boundsInRoot)
        assertEquals(glassLensBounds, lens.fetchSemanticsNode().boundsInRoot)
        composeRule.onNodeWithTag("uclone_nav_HOME").assertIsSelected()
        composeRule.onNodeWithTag("uclone_nav_DATA").assertHasClickAction()
        val before = takeBackdropFrame(inverted = false, solid = true)
        composeRule.runOnIdle { invertBackdrop.value = true }
        val after = takeBackdropFrame(inverted = true, solid = true)
        val samplePoints = navigationSamplePoints(solidBar)
        // Inside the rectangular bounds but outside the rounded cap.
        val cornerX = (solidBar.positionInRoot.x + solidBar.size.width * 0.01f).roundToInt()
        val cornerY = (solidBar.positionInRoot.y + solidBar.size.height * 0.05f).roundToInt()
        assertTrue("the page remains visible outside the capsule", before.pixelAt(cornerX, cornerY) != after.pixelAt(cornerX, cornerY))
        val changedSamples = samplePoints.mapNotNull { (x, y) ->
            val old = before.pixelAt(x, y)
            val new = after.pixelAt(x, y)
            if (old == new) null else "($x,$y): ${old.toUInt().toString(16)} → ${new.toUInt().toString(16)}"
        }
        assertTrue("solid bar samples must not depend on the backdrop: $changedSamples", changedSamples.isEmpty())
    }

    @Test
    fun controlsKeepTouchSizeDisabledStateAndDangerSemantics() {
        composeRule.setContent {
            UCloneTheme {
                GlassBackdropHost(
                    modifier = Modifier.fillMaxSize(),
                    background = {
                        Column {
                            CompactActionButton(
                                text = "删除",
                                onClick = {},
                                modifier = Modifier.testTag("danger_action"),
                                danger = true,
                            )
                            CompactActionButton(
                                text = "不可用",
                                onClick = {},
                                modifier = Modifier.testTag("disabled_action"),
                                enabled = false,
                                primary = true,
                            )
                            UtilityIconButton(
                                imageVector = Icons.Default.Search,
                                contentDescription = "搜索",
                                onClick = {},
                                modifier = Modifier.testTag("toolbar_control"),
                                framed = true,
                            )
                            DialogActionButton(
                                text = "确认删除",
                                onClick = {},
                                danger = true,
                                modifier = Modifier.testTag("danger_dialog_action"),
                            )
                        }
                    },
                    overlay = {},
                )
            }
        }

        composeRule.onNodeWithTag("danger_action")
            .assertHasClickAction()
            .assertHeightIsAtLeast(48.dp)
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "危险操作"))
        composeRule.onNodeWithTag("danger_dialog_action")
            .assertHasClickAction()
            .assertHeightIsAtLeast(48.dp)
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "危险操作"))
        composeRule.onNodeWithTag("disabled_action")
            .assertIsNotEnabled()
            .assertHeightIsAtLeast(48.dp)
        composeRule.onNodeWithTag("toolbar_control")
            .assertHasClickAction()
            .assertHeightIsAtLeast(48.dp)
            .assertWidthIsAtLeast(48.dp)
    }

    @Test
    fun toolRowSupportsFixedPillActionsForDangerousOperations() {
        composeRule.setContent {
            UCloneTheme {
                Column(Modifier.width(320.dp)) {
                    ToolRow(
                        title = "当前 user0 覆盖 user10",
                        description = "复用安全推送链路，先保存 user10 回滚。",
                        actionLabel = "覆盖",
                        onClick = {},
                        danger = true,
                        actionVariant = ToolRowActionVariant.Pill,
                        showDivider = false,
                    )
                }
            }
        }

        composeRule.onNodeWithText("覆盖")
            .assertHasClickAction()
            .assertHeightIsAtLeast(48.dp)
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "危险操作"))
    }

    @Test
    fun backupEntryActionRowSeparatesMetadataActionsAndDeleteProtection() {
        composeRule.setContent {
            UCloneTheme {
                BackupEntryActionRow(
                    backup = BackupEntry(
                        packageName = "com.taobao.taobao",
                        ref = BackupRef(BackupKind.CLONE_ROLLBACK, "latest"),
                        name = "分身回滚 Latest",
                        createdAt = 1_789_632_278_000L,
                        sizeKb = 259_174,
                        sourceUserId = 10,
                        capturedFromUserId = 10,
                        stateKind = PassiveBackupStateKind.CLONE,
                        typeLabel = "分身回滚",
                        path = "/data/adb/uclone/clone_rollback/com.taobao.taobao/latest",
                        reason = "推送到分身前生成",
                        deleteBlockedReason = "当前 CLONE 状态依赖的 MAIN 返回点",
                    ),
                    appLabel = "淘宝",
                    showAppIcon = false,
                    onEdit = {},
                    onRestore = {},
                    onDelete = {},
                )
            }
        }

        composeRule.onNodeWithText("淘宝").assertExists()
        composeRule.onNodeWithText("分身回滚 Latest").assertExists()
        composeRule.onNodeWithText("最新").assertExists()
        composeRule.onNodeWithText("分身回滚 · 来源 user10 · 实采 user10").assertExists()
        composeRule.onNodeWithText("编辑").assertHasClickAction()
        composeRule.onNodeWithText("恢复").assertHasClickAction()
        composeRule.onNodeWithText("删除").assertIsNotEnabled()
        composeRule.onNodeWithText("当前 CLONE 状态依赖的 MAIN 返回点").assertExists()
    }

    @Test
    fun ownershipSummaryKeepsCountsCapacityTimeAndCanonicalPathVisible() {
        composeRule.setContent {
            UCloneTheme {
                WorkspaceOwnershipSummary(
                    WorkspaceOwnershipReport(
                        canonicalRoot = "/data/adb/uclone",
                        totalEntries = 22513,
                        nonRootEntries = 18,
                        totalSizeKb = 4096,
                        scannedAt = 1_789_632_000_000,
                    ),
                )
            }
        }

        composeRule.onNodeWithText("总项数 22513 · 非 root 18").assertExists()
        composeRule.onNodeWithText("容量 4.0 MB · 扫描时间", substring = true).assertExists()
        composeRule.onNodeWithText("规范路径：/data/adb/uclone").assertExists()
    }

    private fun showSelectableTabBar(layoutDirection: LayoutDirection, onSelection: (Destination) -> Unit) {
        composeRule.setContent {
            UCloneTheme {
                var destination by remember { mutableStateOf(Destination.HOME) }
                CompositionLocalProvider(LocalLayoutDirection provides layoutDirection) {
                    Box(Modifier.width(390.dp).height(128.dp)) {
                        FloatingTabBar(
                            destination = destination,
                            onSelect = {
                                destination = it
                                onSelection(it)
                            },
                        )
                    }
                }
            }
        }
    }

    private fun tabBounds(destination: Destination): Rect =
        composeRule.onNodeWithTag("uclone_nav_${destination.name}").fetchSemanticsNode().boundsInRoot

    @Composable
    private fun BottomNavigationBackdropFixture(
        invertBackdrop: Boolean,
        appearance: UCloneAppearance,
        broadSwatches: Boolean = false,
    ) {
        UCloneTheme(appearance = appearance) {
            GlassBackdropHost(
                modifier = Modifier.fillMaxSize(),
                background = {
                    Box(Modifier.fillMaxSize().drawBehind {
                        // A hard, two-colour pattern filling the page makes an unfiltered tint
                        // distinguishable from a real blur/refraction and covers any window height.
                        if (broadSwatches) {
                            val blue = Color(0xFF327EE9)
                            val amber = Color(0xFFF5B844)
                            drawRect(if (invertBackdrop) amber else blue)
                            drawRect(
                                color = if (invertBackdrop) blue else amber,
                                topLeft = Offset(size.width / 2f, 0f),
                                size = Size(size.width / 2f, size.height),
                            )
                        } else {
                            val stripeWidth = 14.dp.roundToPx().coerceAtLeast(1)
                            var x = 0
                            var isLight = !invertBackdrop
                            while (x < size.width) {
                                drawRect(
                                    color = if (isLight) Color.White else Color.Black,
                                    topLeft = Offset(x.toFloat(), 0f),
                                    size = Size(stripeWidth.toFloat(), size.height),
                                )
                                x += stripeWidth
                                isLight = !isLight
                            }
                        }
                    })
                },
                overlay = {
                    FloatingTabBar(
                        destination = Destination.HOME,
                        onSelect = {},
                        modifier = Modifier.align(Alignment.BottomCenter),
                    )
                    // A visible frame marker distinguishes both material states and both page
                    // states. It is outside the navigation and is not part of its samples.
                    Box(
                        Modifier.align(Alignment.Center).size(16.dp)
                            .background(backdropFrameColor(invertBackdrop, appearance.reduceTransparency))
                            .testTag("backdrop_frame_marker"),
                    )
                },
            )
        }
    }

    private fun backdropFrameColor(inverted: Boolean, solid: Boolean): Color = when {
        solid && inverted -> Color.Cyan
        solid -> Color.Blue
        inverted -> Color.Green
        else -> Color.Red
    }

    private fun takeBackdropFrame(inverted: Boolean, solid: Boolean): Bitmap {
        val marker = composeRule.onNodeWithTag("backdrop_frame_marker").fetchSemanticsNode()
        val x = (marker.positionInRoot.x + marker.size.width * 0.5f).roundToInt()
        val y = (marker.positionInRoot.y + marker.size.height * 0.5f).roundToInt()
        val expected = backdropFrameColor(inverted, solid).toArgb()
        var matchingFrame: Bitmap? = null
        // Compose captures its own HW window using PixelCopy, not the compositor's whole
        // display. The marker still proves this is the requested frame, independent of the glass.
        composeRule.waitUntil(conditionDescription = "backdrop frame (inverted=$inverted, solid=$solid)", timeoutMillis = 8_000) {
            val frame = composeRule.onRoot().captureToImage().asAndroidBitmap()
            if (frame.pixelAt(x, y) == expected) {
                matchingFrame = frame
            } else {
                frame.recycle()
            }
            matchingFrame != null
        }
        return checkNotNull(matchingFrame)
    }

    private fun navigationSamplePoints(bar: SemanticsNode): List<Pair<Int, Int>> {
        val position = bar.positionInRoot
        val size = bar.size
        val itemWidth = size.width.toFloat() / topLevelDestinations.size
        return buildList {
            repeat(topLevelDestinations.lastIndex) { index ->
                val x = (position.x + itemWidth * (index + 1)).roundToInt()
                // First and last samples lie inside the rim but outside the reading layer.
                for (fraction in listOf(0.08f, 0.5f, 0.92f)) {
                    add(x to (position.y + size.height * fraction).roundToInt())
                }
            }
        }
    }

    private fun SemanticsNode.interiorSample(x: Float, y: Float): Pair<Int, Int> =
        (positionInRoot.x + size.width * x).roundToInt() to (positionInRoot.y + size.height * y).roundToInt()

    private fun Bitmap.pixelAt(x: Int, y: Int): Int =
        getPixel(x.coerceIn(0, width - 1), y.coerceIn(0, height - 1))

    private fun assertResponsiveRowsStack(fontScale: Float) {
        composeRule.setContent {
            UCloneTheme {
                CompositionLocalProvider(LocalDensity provides Density(density = 1f, fontScale = fontScale)) {
                    Column(Modifier.width(320.dp)) {
                        InfoRow("主系统 user0", "已安装 UID 10332")
                        ToolRow(
                            title = "生成恢复审计包",
                            description = "只读采集文件、权限与上下文证据，不修改数据。",
                            actionLabel = "检查",
                            onClick = {},
                            showDivider = false,
                        )
                        ResponsiveSwitchRow(
                            label = "DE Device Protected 数据",
                            checked = false,
                            onCheckedChange = {},
                        )
                        InstallToolRow(
                            title = "安装并同步到另一侧",
                            description = "安装后同步当前数据、权限与 AppOps；长说明必须完整换行。",
                            onClick = {},
                        )
                        CurrentTaskCard(
                            UiState(
                                currentTask = TaskProgress(
                                    task = responsiveTask(
                                        packageName = "com.example.really.long.package.name",
                                        status = TaskStatus.RUNNING,
                                        finishedAt = null,
                                        currentStage = TaskStage.SOURCE_PREPARE,
                                    ),
                                ),
                            ),
                        )
                        HistoryTaskRow(
                            task = responsiveTask(
                                packageName = "user10",
                                status = TaskStatus.SUCCESS_WITH_WARNINGS,
                                finishedAt = 1_789_632_051_000L,
                            ),
                            expanded = false,
                            first = true,
                            last = true,
                            showDivider = false,
                            selectedPackage = null,
                            onToggle = {},
                            onSelectPackage = {},
                            modifier = Modifier.testTag("responsive_history_row"),
                        )
                    }
                }
            }
        }

        val infoLabel = composeRule.onNodeWithText("主系统 user0").fetchSemanticsNode().boundsInRoot
        val infoValue = composeRule.onNodeWithText("已安装 UID 10332").fetchSemanticsNode().boundsInRoot
        val toolTitle = composeRule.onNodeWithText("生成恢复审计包").fetchSemanticsNode().boundsInRoot
        val toolDescription = composeRule
            .onNodeWithText("只读采集文件、权限与上下文证据，不修改数据。")
            .fetchSemanticsNode()
            .boundsInRoot
        val toolActionNode = composeRule.onNodeWithText("检查")
            .assertHasClickAction()
            .assertHeightIsAtLeast(48.dp)
            .fetchSemanticsNode()
        val toolAction = toolActionNode.boundsInRoot
        val switchLabel = composeRule.onNodeWithText("DE Device Protected 数据").fetchSemanticsNode().boundsInRoot
        val switchControl = composeRule
            .onNode(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Switch))
            .assertHasClickAction()
            .assertHeightIsAtLeast(48.dp)
            .fetchSemanticsNode()
            .boundsInRoot
        val installDescription = composeRule
            .onNodeWithText("安装后同步当前数据、权限与 AppOps；长说明必须完整换行。")
            .fetchSemanticsNode()
            .boundsInRoot
        val installAction = composeRule.onNodeWithText("执行")
            .assertHasClickAction()
            .assertHeightIsAtLeast(48.dp)
            .fetchSemanticsNode()
            .boundsInRoot
        val currentSummary = composeRule
            .onNodeWithText("推送到分身 · 执行中")
            .fetchSemanticsNode()
            .boundsInRoot
        val currentStatus = composeRule.onNodeWithText("准备源数据").fetchSemanticsNode().boundsInRoot
        composeRule.onNodeWithTag("responsive_history_row")
            .assertHasClickAction()
            .assertHeightIsAtLeast(48.dp)
        val historyTime = composeRule
            .onNodeWithText("2026", substring = true, useUnmergedTree = true)
            .fetchSemanticsNode()
            .boundsInRoot
        val historyStatus = composeRule
            .onNodeWithText("完成但有警告", useUnmergedTree = true)
            .fetchSemanticsNode()
            .boundsInRoot
        val historyDuration = composeRule
            .onNodeWithText("51.0 秒", useUnmergedTree = true)
            .fetchSemanticsNode()
            .boundsInRoot

        assertTrue(infoValue.top >= infoLabel.bottom)
        assertTrue(toolDescription.top >= toolTitle.bottom)
        assertTrue(toolAction.top >= toolDescription.bottom)
        assertTrue(switchControl.top >= switchLabel.bottom)
        assertTrue(installAction.top >= installDescription.bottom)
        assertTrue(currentStatus.top >= currentSummary.bottom)
        assertTrue(historyStatus.top >= historyTime.bottom)
        assertTrue(historyDuration.top >= historyStatus.bottom)
    }

    private fun responsiveTask(
        packageName: String,
        status: TaskStatus,
        finishedAt: Long?,
        currentStage: TaskStage? = null,
    ) = TaskRecord(
        id = 1L,
        requestId = "responsive-layout",
        packageName = packageName,
        type = TaskType.PUSH_MAIN_TO_CLONE,
        startedAt = 1_789_632_000_000L,
        finishedAt = finishedAt,
        status = status,
        logPath = "/data/adb/uclone/logs/responsive-layout.log",
        message = status.name,
        currentStage = currentStage,
    )

    private fun distinctSampledColorCount(image: ImageBitmap): Int {
        val pixels = image.toPixelMap()
        val colors = mutableSetOf<Int>()
        val xStep = (pixels.width / 12).coerceAtLeast(1)
        val yStep = (pixels.height / 12).coerceAtLeast(1)
        var y = 0
        while (y < pixels.height) {
            var x = 0
            while (x < pixels.width) {
                colors += pixels[x, y].toArgb()
                x += xStep
            }
            y += yStep
        }
        return colors.size
    }

    private fun distinctSampledColorCount(
        image: Bitmap,
        left: Int,
        top: Int,
        right: Int,
        bottom: Int,
    ): Int {
        val safeLeft = left.coerceIn(0, image.width - 1)
        val safeTop = top.coerceIn(0, image.height - 1)
        val safeRight = right.coerceIn(safeLeft + 1, image.width)
        val safeBottom = bottom.coerceIn(safeTop + 1, image.height)
        val colors = mutableSetOf<Int>()
        val xStep = ((safeRight - safeLeft) / 12).coerceAtLeast(1)
        val yStep = ((safeBottom - safeTop) / 12).coerceAtLeast(1)
        var y = safeTop
        while (y < safeBottom) {
            var x = safeLeft
            while (x < safeRight) {
                colors += image.getPixel(x, y)
                x += xStep
            }
            y += yStep
        }
        return colors.size
    }
}
