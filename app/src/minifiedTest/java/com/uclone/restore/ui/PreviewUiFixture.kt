package com.uclone.restore.ui

import android.app.Application
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.PackageManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.lifecycle.viewModelScope
import com.uclone.restore.UCloneApplication
import com.uclone.restore.crossuser.user.CrossUserCloneCredentialUnlocker
import com.uclone.restore.data.SettingsStore
import com.uclone.restore.launcher.LauncherShortcutController
import com.uclone.restore.model.AppEntry
import com.uclone.restore.model.BackupEntry
import com.uclone.restore.model.BackupKind
import com.uclone.restore.model.BackupRef
import com.uclone.restore.model.CheckResult
import com.uclone.restore.model.EnvironmentStatus
import com.uclone.restore.model.PassiveBackupStateKind
import com.uclone.restore.model.RestoreBackupEntry
import com.uclone.restore.model.RiskLevel
import com.uclone.restore.model.TaskRecord
import com.uclone.restore.model.TaskStatus
import com.uclone.restore.model.TaskType
import com.uclone.restore.model.UCloneSettings
import com.uclone.restore.model.User10CeState
import com.uclone.restore.root.RootEnvironmentChecker
import com.uclone.restore.root.RootShellExecutor
import com.uclone.restore.root.ShellResult
import com.uclone.restore.sync.PackageInspector
import com.uclone.restore.sync.SyncEngine
import com.uclone.restore.sync.TaskCoordinator
import com.uclone.restore.sync.TaskLogStore
import java.util.Calendar
import java.util.GregorianCalendar
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.cancel

/** Target-APK fixture for minifiedTest only. The UI and navigation remain the production ones. */
internal class PreviewUiFixture(targetContext: Context) {
    private val rootAttempts = AtomicInteger()
    private val shell = object : RootShellExecutor {
        override suspend fun exec(command: String, timeoutSeconds: Long): ShellResult {
            rootAttempts.incrementAndGet()
            error("Preview rejects all Root calls before I/O")
        }
    }
    private val repository = TaskLogStore(shell) // No history file or legacy file: memory only.
    private val app = PreviewApplication(targetContext.packageName)
    private val viewModel = UCloneViewModel(
        app,
        (targetContext.applicationContext as UCloneApplication).container.copy(
            settingsStore = SettingsStore(app),
            packageInspector = PackageInspector(app, shell),
            launcherShortcutController = LauncherShortcutController(app),
            syncEngine = SyncEngine(shell, RootEnvironmentChecker(shell), repository, app.packageName),
            taskRepository = repository,
            taskCoordinator = TaskCoordinator(repository),
            crossUserCloneCredentialUnlocker = CrossUserCloneCredentialUnlocker(shell),
        ),
    )

    @Composable
    fun Content(state: UiState, appearance: MutableState<UCloneAppearance>) {
        val interactions by viewModel.state.collectAsState()
        // Use the real selection/search callbacks without reading the ViewModel's live device snapshot.
        UCloneAppContent(
            state.copy(selectedPackage = interactions.selectedPackage, search = interactions.search),
            viewModel,
            appearance,
        )
    }

    fun verifyReadOnly() {
        // The current VM starts one environment refresh; the very first fake Root request aborts it.
        check(rootAttempts.get() <= 1) { "Unexpected Root request during preview navigation" }
        check(repository.all().isEmpty()) { "A preview action must not admit a real task" }
    }

    fun close() = viewModel.viewModelScope.cancel()

    fun state(libraryPopulated: Boolean = true): UiState {
        val apps = listOf(
            app(WECHAT, "微信", 10401, sizeKb = 292_864, snapshotTime = time(26, 22, 15)),
            app(COOLAPK, "酷安", 10402, sizeKb = 49_766, snapshotTime = time(26, 21, 8)),
            app(FIREFOX, "Firefox", 10403),
            app("com.miui.notes", "便签", 10404, system = true, clone = false),
            app("com.miui.gallery", "相册", 10405, system = true),
            app("com.android.fileexplorer", "文件管理", 10406, system = true, clone = false),
        )
        val fixed = RestoreBackupEntry(
            COOLAPK, "persistent_main", time(27, 8, 56), 49_766, "用于还原主数据，不等同于事务回滚。",
            isActiveSwitchBackup = true, stateKind = PassiveBackupStateKind.MAIN, isPersistentStateBackup = true,
        )
        val undo = RestoreBackupEntry(
            WECHAT, "undo-wechat", time(25, 18, 14), 292_864, "一次恢复前保护的主系统数据。",
            isActiveSwitchBackup = false, stateKind = PassiveBackupStateKind.MAIN,
        )
        val cloneUndo = RestoreBackupEntry(
            WECHAT, "latest", time(27, 9, 24), 292_864, "覆盖分身前保存的分身原数据。",
            isActiveSwitchBackup = false, isCloneRollback = true, stateKind = PassiveBackupStateKind.CLONE,
        )
        val backups = listOf(
            BackupEntry(
                packageName = FIREFOX,
                ref = BackupRef(BackupKind.MANUAL, "manual-firefox"),
                name = "更新前留档",
                createdAt = time(27, 9, 31),
                sizeKb = 94_618,
                sourceUserId = 0,
                capturedFromUserId = 0,
                stateKind = PassiveBackupStateKind.MAIN,
                typeLabel = "命名备份",
                path = "/data/adb/uclone/snapshots/$FIREFOX/manual/manual-firefox",
                reason = "独立保存的命名备份。",
            ),
            indexed(fixed, BackupKind.MAIN_ROLLBACK, "固定 MAIN 返回点", "固定 MAIN 返回点", 0),
            indexed(undo, BackupKind.MAIN_ROLLBACK, "恢复前的主数据", "主系统侧备份", 0),
            indexed(cloneUndo, BackupKind.CLONE_ROLLBACK, "推送前的分身数据", "分身回滚", 10),
        ) + apps.take(2).map {
            BackupEntry(
                packageName = it.packageName,
                ref = BackupRef(BackupKind.ACTIVE, "active"),
                name = "分身主动快照",
                createdAt = requireNotNull(it.lastSnapshotAt),
                sizeKb = it.snapshotSizeKb,
                sourceUserId = 10,
                capturedFromUserId = 10,
                stateKind = PassiveBackupStateKind.CLONE,
                typeLabel = "主动快照",
                path = "/data/adb/uclone/snapshots/${it.packageName}/active",
                reason = "分身主动快照。",
            )
        }
        return UiState(
            settings = UCloneSettings(favoritePackages = setOf(WECHAT, COOLAPK, FIREFOX)),
            environment = EnvironmentStatus(
                root = CheckResult(true, "uid=0(root)"),
                currentUser = "0",
                user0Present = true,
                user10Present = true,
                user10State = "RUNNING_UNLOCKED",
                user10CeBaseReadable = CheckResult(true, "可读"),
                user10DeBaseReadable = CheckResult(true, "可读"),
                dataAdbWritable = CheckResult(true, "可写"),
                snapshotDirReady = CheckResult(true, "已准备"),
            ),
            apps = if (libraryPopulated) apps else apps.map { it.copy(lastSnapshotAt = null, snapshotSizeKb = null) },
            history = listOf(
                record(1002, WECHAT, TaskType.PUSH_MAIN_TO_CLONE, time(27, 9, 24), TaskStatus.SUCCESS_WITH_WARNINGS,
                    "文件数据已写入分身；部分权限 / AppOps 未迁移。"),
                record(1001, COOLAPK, TaskType.SWITCH_TO_CLONE_STATE, time(27, 8, 56), TaskStatus.SUCCESS,
                    "已切换到分身态。固定 MAIN 返回点已保留。"),
                record(1000, WECHAT, TaskType.CAPTURE_SNAPSHOT_FROM_CLONE, time(26, 22, 15), TaskStatus.SUCCESS,
                    "已保存分身主动快照，未覆盖两侧 App 数据。"),
            ),
            restoreBackups = if (libraryPopulated) listOf(fixed, undo) else emptyList(),
            cloneRollbackBackups = if (libraryPopulated) listOf(cloneUndo) else emptyList(),
            backups = if (libraryPopulated) backups else emptyList(),
            switchRollbackIds = if (libraryPopulated) mapOf(COOLAPK to fixed.rollbackId) else emptyMap(),
            confirmedMainPackages = setOf(WECHAT),
            unknownSwitchPackages = if (libraryPopulated) setOf(FIREFOX) else setOf(FIREFOX, COOLAPK),
        )
    }

    fun homeNotStartedState(): UiState {
        val initial = state()
        return initial.copy(environment = requireNotNull(initial.environment).copy(
            user10State = "SHUTDOWN",
            user10CeState = User10CeState.NotStarted,
            user10CeBaseReadable = CheckResult(false, "分身未启动"),
            user10DeBaseReadable = CheckResult(false, "分身未启动"),
        ))
    }

    fun scrollingAppsState(): UiState {
        val initial = state()
        // These inert rows only extend scene 13; all other captures keep the original six apps.
        val extra = listOf(
            "calendar" to "日历", "contacts" to "联系人", "camera" to "相机", "calculator" to "计算器",
            "recorder" to "录音机", "clock" to "时钟", "mail" to "邮件", "video" to "视频",
            "weather" to "天气", "maps" to "地图", "music" to "音乐", "reader" to "阅读",
        ).mapIndexed { index, (slug, label) ->
            app("preview.uclone.$slug", label, 10407 + index, system = true, clone = index % 2 == 0)
        }
        return initial.copy(apps = initial.apps + extra)
    }

    private fun app(
        packageName: String, label: String, uid: Int, system: Boolean = false, clone: Boolean = true,
        sizeKb: Long? = null, snapshotTime: Long? = null,
    ) = AppEntry(
        packageName, label, true, clone, uid, if (clone) 1_000_000 + uid else null, system,
        if (system) RiskLevel.SYSTEM else RiskLevel.NORMAL, snapshotTime, sizeKb, null,
    )

    private fun indexed(backup: RestoreBackupEntry, kind: BackupKind, name: String, label: String, sourceUserId: Int): BackupEntry {
        val directory = if (kind == BackupKind.CLONE_ROLLBACK) "clone_rollback" else "rollback"
        return BackupEntry(
            packageName = backup.packageName,
            ref = BackupRef(kind, backup.rollbackId),
            name = name,
            createdAt = backup.createdAt,
            sizeKb = backup.sizeKb,
            sourceUserId = sourceUserId,
            capturedFromUserId = sourceUserId,
            stateKind = backup.stateKind,
            typeLabel = label,
            path = "/data/adb/uclone/$directory/${backup.packageName}/${backup.rollbackId}",
            reason = backup.reason,
            deleteBlockedReason = if (backup.isActiveSwitchBackup) "当前 CLONE 状态依赖的 MAIN 返回点" else null,
        )
    }

    private fun record(id: Long, app: String, type: TaskType, time: Long, status: TaskStatus, message: String) = TaskRecord(
        id, "preview-$id", app, type, time - 12_000L, time, status,
        "/data/adb/uclone/logs/preview-$id.log", message,
    )

    private fun time(day: Int, hour: Int, minute: Int) = GregorianCalendar(2026, Calendar.NOVEMBER, day, hour, minute).timeInMillis

    private companion object {
        const val WECHAT = "com.tencent.mm"
        const val COOLAPK = "com.coolapk.market"
        const val FIREFOX = "org.mozilla.firefox"
    }
}

/** Detached owner: even an accidental final click has no service or persisted settings context. */
private class PreviewApplication(private val targetPackage: String) : Application() {
    override fun getApplicationContext(): Context = this
    override fun getPackageName(): String = targetPackage
    override fun getSharedPreferences(name: String?, mode: Int): SharedPreferences = PreviewPreferences
    override fun getPackageManager(): PackageManager = error("No package operations in preview")
    override fun startService(service: Intent): ComponentName? = error("No services in preview")
    override fun startForegroundService(service: Intent): ComponentName? = error("No services in preview")
}

private object PreviewPreferences : SharedPreferences {
    override fun getAll(): Map<String, *> = emptyMap<String, Any>()
    override fun getString(key: String?, defValue: String?): String? = defValue
    override fun getStringSet(key: String?, defValues: MutableSet<String>?): MutableSet<String>? = defValues
    override fun getInt(key: String?, defValue: Int): Int = defValue
    override fun getLong(key: String?, defValue: Long): Long = defValue
    override fun getFloat(key: String?, defValue: Float): Float = defValue
    override fun getBoolean(key: String?, defValue: Boolean): Boolean = defValue
    override fun contains(key: String?): Boolean = false
    override fun edit(): SharedPreferences.Editor = error("No persisted preferences in preview")
    override fun registerOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener?) = Unit
    override fun unregisterOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener?) = Unit
}
