package com.uclone.restore.ui

import com.uclone.restore.model.AppEntry
import com.uclone.restore.model.BackupEntry
import com.uclone.restore.model.BackupKind
import com.uclone.restore.model.BackupRef
import com.uclone.restore.model.PassiveBackupStateKind
import com.uclone.restore.model.RestoreBackupEntry
import com.uclone.restore.model.RiskLevel
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class BackupBrowserTest {
    @Test
    fun classifiesEveryBackupKindByPurposeWithoutGuessingTheCapturedUser() {
        val expected = mapOf(
            BackupKind.MANUAL to BackupBrowseCategory.ACTIVE,
            BackupKind.ACTIVE to BackupBrowseCategory.ACTIVE,
            BackupKind.HISTORY to BackupBrowseCategory.ACTIVE,
            BackupKind.MAIN_ROLLBACK to BackupBrowseCategory.MAIN,
            BackupKind.CLONE_ROLLBACK to BackupBrowseCategory.CLONE,
        )
        val rows = browseBackups(UiState(backups = BackupKind.entries.map { fixture(it, "same-id") }))
        assertEquals(expected, rows.associate { it.ref.kind to it.category })
        assertEquals(expected.size, rows.map { it.key }.distinct().size)
        assertTrue(rows.all { row -> row.indexed?.let { it.sourceUserId == 0 && it.capturedFromUserId == 10 } == true })
    }

    @Test
    fun mergesOverlappingRowsAndKeepsBothIndexedMetadataAndEstablishedShortcuts() {
        val main = rollback("persistent_main", stateKind = PassiveBackupStateKind.MAIN)
        val clone = rollback("latest", clone = true)
        val indexedMain = fixture(BackupKind.MAIN_ROLLBACK, "persistent_main").copy(deleteBlockedReason = "当前 CLONE 状态依赖的 MAIN 返回点")
        val rows = browseBackups(
            UiState(
                apps = listOf(snapshot()),
                restoreBackups = listOf(main),
                cloneRollbackBackups = listOf(clone),
                backups = listOf(fixture(BackupKind.ACTIVE, "active"), indexedMain, fixture(BackupKind.CLONE_ROLLBACK, "latest")),
            ),
        ).associateBy { it.category }
        assertEquals(3, rows.size)
        assertNotNull(rows.getValue(BackupBrowseCategory.ACTIVE).snapshot)
        val mainRow = rows.getValue(BackupBrowseCategory.MAIN)
        assertTrue(mainRow.hasMainRollbackShortcut)
        assertTrue(mainRow.isFixedMainReturnPoint)
        assertFalse(assertNotNull(mainRow.indexed).canDelete)
        assertTrue(rows.getValue(BackupBrowseCategory.CLONE).isLatestCloneRollback)
    }

    @Test
    fun keepsLegacyOnlyRowsAndNeverConflatesDifferentPackagesWithTheSameId() {
        val rows = browseBackups(
            UiState(
                apps = listOf(snapshot()),
                restoreBackups = listOf(rollback("persistent_main")),
                backups = listOf(fixture(BackupKind.ACTIVE, "active").copy(packageName = "com.example.other")),
            ),
        )
        val main = rows.single { it.category == BackupBrowseCategory.MAIN }
        assertFalse(main.isFixedMainReturnPoint)
        assertEquals(3, rows.map { it.key }.distinct().size)
        assertEquals(setOf("com.example.test", "com.example.other"), rows.filter { it.category == BackupBrowseCategory.ACTIVE }.map { it.packageName }.toSet())
        assertTrue(browseBackups(UiState()).isEmpty())
    }

    private fun fixture(kind: BackupKind, id: String) = BackupEntry(
        packageName = "com.example.test", ref = BackupRef(kind, id), name = "样例",
        createdAt = 120L, sizeKb = 100L, sourceUserId = 0, capturedFromUserId = 10, stateKind = null,
        typeLabel = "样例", path = "", reason = "",
    )

    private fun rollback(id: String, clone: Boolean = false, stateKind: PassiveBackupStateKind? = null) = RestoreBackupEntry(
        packageName = "com.example.test", rollbackId = id, createdAt = 100L, sizeKb = 99L,
        reason = "样例", isActiveSwitchBackup = false, isCloneRollback = clone, stateKind = stateKind,
    )

    private fun snapshot() = AppEntry(
        packageName = "com.example.test", label = "样例", user0Installed = true, user10Installed = true,
        user0Uid = null, user10Uid = null, isSystemApp = false, riskLevel = RiskLevel.NORMAL,
        lastSnapshotAt = 100L, snapshotSizeKb = 99L, lastRestoreAt = null,
    )
}
