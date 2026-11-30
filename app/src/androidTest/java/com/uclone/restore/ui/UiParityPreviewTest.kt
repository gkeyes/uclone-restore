package com.uclone.restore.ui

import android.content.ContentValues
import android.graphics.Bitmap
import android.os.Environment
import android.provider.MediaStore
import android.util.Log
import android.view.inspector.WindowInspector
import androidx.activity.ComponentActivity
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToKey
import androidx.compose.ui.unit.Density
import androidx.test.platform.app.InstrumentationRegistry
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test

/** Production Compose routes on the minified test APK; the only output I/O is opt-in screenshot export. */
class UiParityPreviewTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val instrumentation get() = InstrumentationRegistry.getInstrumentation()
    private val exportEnabled get() = InstrumentationRegistry.getArguments().getString("ucloneCapturePreview") == "true"
    private lateinit var fixture: PreviewUiFixture
    private lateinit var snapshot: MutableState<UiState>
    private val appearance = mutableStateOf(UCloneAppearance(mode = UCloneThemeMode.LIGHT))

    @After
    fun closeFixture() {
        if (::fixture.isInitialized) {
            try {
                fixture.verifyReadOnly()
            } finally {
                fixture.close()
            }
        }
    }

    @Test
    fun workbenchAppsAndAppDetail() {
        mount()
        capture("01-home.png", text("工作台"), text("收藏 App"))

        tab("APPS")
        capture("02-apps.png", composeRule.onNodeWithTag("app_catalog_search"), text("6 个 App"), text("酷安"))

        text("酷安").assertHasClickAction().performClick()
        capture("03-app-detail.png", text("酷安"), text("CLONE 分数据"), text("当前应用的备份 · 2"))
    }

    @Test
    fun emptyAndPopulatedDataLibraryWithReadOnlyRestorePreview() {
        mount(libraryPopulated = false)
        tab("DATA")
        val allBackups = composeRule.onNodeWithTag("backup_filter_ALL")
        allBackups.assertIsSelected()
        capture("04-data-empty.png", text("0 份备份"), text("暂无备份"), text("前往应用"))

        composeRule.runOnIdle { snapshot.value = fixture.state() }
        val manualBackup = composeRule.onNodeWithTag("backup_row_org.mozilla.firefox:manual:manual-firefox")
        capture("05-data-list.png", text("6 份备份"), manualBackup)

        manualBackup.assertHasClickAction().performClick()
        capture("06-backup-detail.png", text("更新前留档"), text("备份信息"), text("恢复目标"))

        // Target selection and Next only control the local sheet; never press 确认恢复.
        text("选择").performScrollTo().assertHasClickAction().performClick()
        text("下一步").assertIsNotEnabled()
        text("主系统 user0").assertHasClickAction().performClick().assertIsSelected()
        text("下一步").assertIsEnabled().performClick()
        text("确认恢复").assertHasClickAction().assertIsEnabled()
        capture(
            "07-restore-review.png",
            text("确认覆盖目标数据"), text("主系统 user0"), text("确认恢复"),
            text("影响"), text("保护"), text("失败"),
        )
        text("取消").assertHasClickAction().performClick()
    }

    @Test
    fun historySettingsDiagnosticsAndDarkSolidData() {
        mount()
        tab("HISTORY")
        capture("08-history.png", text("任务记录"), text("3 条记录"), text("完成但有警告"))

        tab("SETTINGS")
        capture("09-settings.png", text("外观"), text("浅色"), text("降低透明度"))

        tab("HOME")
        text("查看环境诊断").assertHasClickAction().performClick()
        capture("10-diagnostics.png", text("环境诊断"), text("已授权 · uid=0"), text("分身 CE"))

        composeRule.onNodeWithTag("uclone_back").assertHasClickAction().performClick()
        composeRule.onNodeWithTag("uclone_nav_HOME").assertIsSelected()
        composeRule.runOnIdle { appearance.value = UCloneAppearance(UCloneThemeMode.DARK, reduceTransparency = true) }
        tab("DATA")
        capture("11-dark-solid.png", text("6 份备份"), composeRule.onNodeWithContentDescription("切换为浅色"))
    }

    @Test
    fun notStartedHomeAndScrolledApps() {
        mount()
        // Change only the rendered snapshot; never tap 启动分身 or run a check.
        composeRule.runOnIdle { snapshot.value = fixture.homeNotStartedState() }
        capture(
            "12-home-not-started.png",
            text("分身未启动"),
            composeRule.onNodeWithTag("home_clone_user_icon", useUnmergedTree = true),
            composeRule.onNodeWithTag("home_environment_artwork", useUnmergedTree = true),
        )

        composeRule.runOnIdle { snapshot.value = fixture.scrollingAppsState() }
        tab("APPS")
        // Use the app row's production LazyColumn key, not gesture velocity or an index.
        composeRule.onNode(SemanticsMatcher.keyIsDefined(SemanticsActions.ScrollToIndex))
            .performScrollToKey("org.mozilla.firefox")
        val firefox = text("Firefox").assertIsDisplayed()
        val chrome = composeRule.onNodeWithTag("uclone_top_navigation", useUnmergedTree = true)
        val top = firefox.fetchSemanticsNode().boundsInRoot.top
        val chromeBottom = chrome.fetchSemanticsNode().boundsInRoot.bottom
        val density = composeRule.activity.resources.displayMetrics.density
        assertTrue("Firefox must be anchored near the scrolled top chrome", top < chromeBottom + 64f * density)
        capture("13-apps-scrolled.png", firefox, chrome, composeRule.onNodeWithTag("uclone_nav_APPS"))
    }

    private fun mount(libraryPopulated: Boolean = true) {
        composeRule.activityRule.scenario.onActivity { activity ->
            val config = activity.resources.configuration
            val compactPortrait = config.screenWidthDp in 320..599 && config.screenHeightDp > config.screenWidthDp
            if (exportEnabled) assertTrue("Preview export needs a compact portrait emulator", compactPortrait)
            else assumeTrue("Preview routes use the compact portrait tab bar", compactPortrait)
            activity.enableEdgeToEdge()
        }
        fixture = PreviewUiFixture(instrumentation.targetContext)
        snapshot = mutableStateOf(fixture.state(libraryPopulated))
        composeRule.setContent {
            val deviceDensity = LocalDensity.current.density
            CompositionLocalProvider(LocalDensity provides Density(deviceDensity, fontScale = 1f)) {
                fixture.Content(snapshot.value, appearance)
            }
        }
    }

    private fun tab(destination: String) {
        composeRule.onNodeWithTag("uclone_nav_$destination").assertHasClickAction().performClick().assertIsSelected()
    }

    private fun text(label: String) = composeRule.onNodeWithText(label)

    private fun capture(fileName: String, vararg expected: SemanticsNodeInteraction) {
        expected.forEach { it.assertIsDisplayed() }
        fixture.verifyReadOnly()
        if (!exportEnabled) return
        composeRule.waitForIdle()
        awaitPresentedFrame()
        val bitmap = requireNotNull(instrumentation.uiAutomation.takeScreenshot()) { "No window screenshot for $fileName" }
        try {
            val density = composeRule.activity.resources.displayMetrics.density
            check(bitmap.width > 0 && bitmap.height > 0)
            export(fileName, bitmap)
            Log.i("UClonePreview", "$fileName px=${bitmap.width}x${bitmap.height} density=$density widthDp=${bitmap.width / density} fontScale=1.0")
        } finally {
            bitmap.recycle()
        }
    }

    private fun awaitPresentedFrame() {
        val committed = CountDownLatch(1)
        val fallback = composeRule.activity.window.decorView
        instrumentation.runOnMainSync {
            // The final review is a separate window; wait on its focused decor, not the underlying page.
            val root = WindowInspector.getGlobalWindowViews().lastOrNull {
                it.isAttachedToWindow && it.isShown && it.hasWindowFocus()
            } ?: fallback
            if (root.isHardwareAccelerated) {
                root.viewTreeObserver.registerFrameCommitCallback {
                    root.postOnAnimation { committed.countDown() }
                }
                root.invalidate()
            } else {
                root.invalidate()
                root.postOnAnimation { root.postOnAnimation { committed.countDown() } }
            }
        }
        assertTrue("Timed out waiting for the actual window frame", committed.await(5, TimeUnit.SECONDS))
        instrumentation.waitForIdleSync()
    }

    private fun export(fileName: String, bitmap: Bitmap) {
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
            put(MediaStore.MediaColumns.MIME_TYPE, "image/png")
            put(MediaStore.MediaColumns.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/UClonePreview")
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }
        val resolver = instrumentation.targetContext.contentResolver
        val destination = MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        val image = requireNotNull(resolver.insert(destination, values)) { "Cannot create $fileName" }
        var published = false
        try {
            resolver.query(image, arrayOf(MediaStore.MediaColumns.DISPLAY_NAME), null, null, null).use { cursor ->
                check(cursor != null && cursor.moveToFirst()) { "Could not resolve preview image name" }
                assertEquals("The emulator preview folder should be fresh", fileName, cursor.getString(0))
            }
            requireNotNull(resolver.openOutputStream(image, "w")).use { stream ->
                check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream)) { "Cannot encode $fileName" }
            }
            val ready = ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }
            check(resolver.update(image, ready, null, null) == 1) { "Cannot publish $fileName" }
            published = true
        } finally {
            if (!published) resolver.delete(image, null, null) // Only the new, unpublished row owned by this test.
        }
    }
}
