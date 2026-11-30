package com.uclone.restore.ui

import com.uclone.restore.model.AppEntry
import com.uclone.restore.model.BackupEntry
import com.uclone.restore.model.BackupKind
import com.uclone.restore.model.BackupRef
import com.uclone.restore.model.PassiveBackupStateKind
import com.uclone.restore.model.RestoreBackupEntry

internal enum class BackupBrowseCategory(val label: String) {
    ALL("全部"),
    ACTIVE("主动备份"),
    MAIN("主系统侧"),
    CLONE("分身回滚"),
}

/** One visible item per package/kind/id. Keep old entry points without duplicating their rows. */
internal data class BackupBrowserEntry(
    val packageName: String,
    val ref: BackupRef,
    val indexed: BackupEntry? = null,
    val snapshot: AppEntry? = null,
    val rollback: RestoreBackupEntry? = null,
) {
    val key: String get() = "$packageName:${ref.stableKey}"
    val category: BackupBrowseCategory
        get() = when (ref.kind) {
            BackupKind.MANUAL, BackupKind.ACTIVE, BackupKind.HISTORY -> BackupBrowseCategory.ACTIVE
            BackupKind.MAIN_ROLLBACK -> BackupBrowseCategory.MAIN
            BackupKind.CLONE_ROLLBACK -> BackupBrowseCategory.CLONE
        }
    val typeLabel: String
        get() = when (ref.kind) {
            BackupKind.MANUAL -> "命名备份"
            BackupKind.ACTIVE -> "主动快照"
            BackupKind.HISTORY -> "历史快照"
            BackupKind.MAIN_ROLLBACK -> when {
                isFixedMainReturnPoint -> "固定 MAIN 返回点"
                ref.id in setOf("persistent_clone", "persistent_clone.previous") -> "旧版 CLONE 备份"
                else -> "主系统侧备份"
            }
            BackupKind.CLONE_ROLLBACK -> "分身回滚"
        }
    val title: String get() = indexed?.name?.takeIf { it.isNotBlank() } ?: typeLabel
    val createdAt: Long? get() = (indexed?.createdAt ?: rollback?.createdAt ?: snapshot?.lastSnapshotAt)?.takeIf { it > 0L }
    val sizeKb: Long? get() = indexed?.sizeKb ?: rollback?.sizeKb ?: snapshot?.snapshotSizeKb
    val isLatestCloneRollback: Boolean
        get() = ref.kind == BackupKind.CLONE_ROLLBACK && ref.id == "latest" && rollback?.isCloneRollback == true
    val hasMainRollbackShortcut: Boolean
        get() = ref.kind == BackupKind.MAIN_ROLLBACK && rollback != null
    val isFixedMainReturnPoint: Boolean
        get() = hasMainRollbackShortcut && ref.id == "persistent_main" && rollback?.stateKind == PassiveBackupStateKind.MAIN
}

internal fun browseBackups(state: UiState): List<BackupBrowserEntry> {
    val rows = linkedMapOf<Pair<String, BackupRef>, BackupBrowserEntry>()
    fun include(entry: BackupBrowserEntry) {
        val key = entry.packageName to entry.ref
        val previous = rows[key]
        rows[key] = if (previous == null) entry else previous.copy(
            indexed = previous.indexed ?: entry.indexed,
            snapshot = previous.snapshot ?: entry.snapshot,
            rollback = previous.rollback ?: entry.rollback,
        )
    }
    state.backups.forEach { backup -> include(BackupBrowserEntry(backup.packageName, backup.ref, indexed = backup)) }
    state.apps.filter { it.lastSnapshotAt != null }.forEach { app ->
        include(BackupBrowserEntry(app.packageName, BackupRef(BackupKind.ACTIVE, "active"), snapshot = app))
    }
    state.restoreBackups.forEach { backup ->
        include(BackupBrowserEntry(backup.packageName, BackupRef(BackupKind.MAIN_ROLLBACK, backup.rollbackId), rollback = backup))
    }
    state.cloneRollbackBackups.forEach { backup ->
        include(BackupBrowserEntry(backup.packageName, BackupRef(BackupKind.CLONE_ROLLBACK, backup.rollbackId), rollback = backup))
    }
    return rows.values.sortedWith(
        compareByDescending<BackupBrowserEntry> { it.createdAt ?: 0L }.thenBy { it.key },
    )
}
