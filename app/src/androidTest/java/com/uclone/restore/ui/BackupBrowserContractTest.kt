package com.uclone.restore.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import com.uclone.restore.model.BackupEntry
import com.uclone.restore.model.BackupKind
import com.uclone.restore.model.BackupRef
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class BackupBrowserContractTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun libraryEmptyShowsOneApplicationEntryAndHidesRawPaths() {
        var openCount = 0
        composeRule.setContent {
            UCloneTheme {
                Box(Modifier.width(390.dp)) {
                    DataScreen(UiState(), Modifier, BackupBrowseCategory.ALL, {}, {}, { openCount++ })
                }
            }
        }
        composeRule.onNodeWithText("暂无备份").assertExists()
        composeRule.onNodeWithText("暂无主动备份").assertDoesNotExist()
        composeRule.onNodeWithText("/data/adb/uclone").assertDoesNotExist()
        composeRule.onNodeWithText("前往应用").assertHasClickAction().performClick()
        composeRule.runOnIdle { assertEquals(1, openCount) }
    }

    @Test
    fun backupCategoryControlsVisibleRowsAndOpensTheExactIdentity() {
        val key = BackupRef(BackupKind.MANUAL, "local-test")
        val backup = BackupEntry(
            packageName = "com.example.fixture", ref = key, name = "本地样例备份", createdAt = 100L,
            sizeKb = 24L, sourceUserId = 0, capturedFromUserId = 10, stateKind = null,
            typeLabel = "命名备份", path = "", reason = "",
        )
        var opened: Pair<String, BackupRef>? = null
        composeRule.setContent {
            UCloneTheme {
                var selected by remember { mutableStateOf(BackupBrowseCategory.ALL) }
                Box(Modifier.width(390.dp)) {
                    DataScreen(
                        state = UiState(backups = listOf(backup)),
                        modifier = Modifier,
                        selectedCategory = selected,
                        onSelectCategory = { selected = it },
                        onOpenBackup = { opened = it.packageName to it.ref },
                        onOpenApps = {},
                    )
                }
            }
        }
        composeRule.onNodeWithTag("backup_filter_CLONE").performClick().assertIsSelected()
        composeRule.onNodeWithText("这一类暂时没有备份").assertExists()
        composeRule.onNodeWithText("本地样例备份").assertDoesNotExist()
        composeRule.onNodeWithText("查看全部").performClick()
        composeRule.onNodeWithTag("backup_filter_ALL").assertIsSelected()
        composeRule.onNodeWithTag("backup_row_${backup.packageName}:${key.stableKey}").assertHasClickAction().performClick()
        composeRule.runOnIdle { assertEquals(backup.packageName to key, opened) }
    }
}
