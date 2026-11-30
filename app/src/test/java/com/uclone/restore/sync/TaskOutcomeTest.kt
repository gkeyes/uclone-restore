package com.uclone.restore.sync

import com.uclone.restore.model.CloneSessionPolicy
import com.uclone.restore.model.SwitchSafetyMode
import com.uclone.restore.model.TaskRecord
import com.uclone.restore.model.TaskStatus
import com.uclone.restore.model.TaskType
import com.uclone.restore.model.UCloneSettings
import com.uclone.restore.root.ShellResult
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class TaskOutcomeTest {
    @Test
    fun automaticRollbackHasDedicatedTerminalStatus() {
        val result = ShellResult(90, "AUTO_ROLLBACK_SUCCESS originalExit=58", "")

        assertEquals(TaskStatus.ROLLED_BACK, TaskOutcome.status(result))
        assertEquals("操作失败，已自动恢复操作前数据", TaskOutcome.failureMessage(TaskStatus.ROLLED_BACK))
    }

    @Test
    fun safeReturnRollbackRestoresMainButRetainsProvenCloneSync() {
        val settings = UCloneSettings(mainUserId = 2, cloneUserId = 11)
        val output = """
            SWITCH_RETURN_PRECHECK:plan=SYNC_SAFE safety=SAFE mainUser=2 cloneUser=11 mainReturn=persistent_main
            SAFE_CLONE_CHECKPOINT_SYNCED:path=/data/adb/uclone/rollback/com.example.app/switch_checkpoint_1 parts=2 items=7
            UCLONE_STAGE_BEGIN:AUTO_ROLLBACK
            AUTO_ROLLBACK_SUCCESS originalExit=58
        """.trimIndent()
        val status = TaskOutcome.status(ShellResult(90, output, ""))
        val message = TaskOutcome.restoreMainMessage(status, output, settings)
        val history = assertNotNull(TaskOutcome.restoreHistoryResult(restoreRecord(status, message)))

        assertEquals(TaskStatus.ROLLED_BACK, status)
        assertEquals("主系统 user2：已回滚至操作前的 CLONE", history.main)
        assertEquals("分身系统 user11：同步已保留（未回滚）", history.clone)
        assertEquals(message, history.message())
    }

    @Test
    fun safeDiscardRollbackDoesNotClaimAnyCloneDataWrite() {
        val settings = UCloneSettings(cloneUserId = 11, cloneSessionPolicy = CloneSessionPolicy.DISCARD_ON_MAIN_RETURN)
        val output = "AUTO_ROLLBACK_SUCCESS originalExit=58"
        val status = TaskOutcome.status(ShellResult(90, output, ""))
        val message = TaskOutcome.restoreMainMessage(status, output, settings)
        val history = assertNotNull(TaskOutcome.restoreHistoryResult(restoreRecord(status, message)))

        assertEquals("主系统 user0：已回滚至操作前的 CLONE", history.main)
        assertEquals("分身系统 user11：App 数据未写入", history.clone)
    }

    @Test
    fun rollbackWithNoStandaloneSyncMarkerDoesNotInferThatCloneSyncSucceeded() {
        val output = """
            SWITCH_RETURN_PRECHECK:plan=SYNC_SAFE safety=SAFE mainUser=0 cloneUser=10 mainReturn=persistent_main
            note: SAFE_CLONE_CHECKPOINT_SYNCED:path=/tmp/not-a-marker
            AUTO_ROLLBACK_SUCCESS originalExit=58
        """.trimIndent()
        val status = TaskOutcome.status(ShellResult(90, output, ""))
        val message = TaskOutcome.restoreMainMessage(status, output, UCloneSettings(), outputTruncated = true)
        val history = assertNotNull(TaskOutcome.restoreHistoryResult(restoreRecord(status, message)))

        assertContains(history.main, "已回滚")
        assertEquals("分身系统 user10：同步结果未确认", history.clone)
        assertContains(history.details, "查看任务日志")
    }

    @Test
    fun provenCloneSyncDoesNotTurnASecondStageFailureIntoNoWrites() {
        val status = TaskStatus.FAILED
        val output = "SAFE_CLONE_CHECKPOINT_SYNCED:path=/tmp/checkpoint parts=2 items=7\nERR_INSUFFICIENT_SPACE:stage=restore"
        val message = TaskOutcome.restoreMainMessage(status, output, UCloneSettings()) { "任务未写入数据" }
        val history = assertNotNull(TaskOutcome.restoreHistoryResult(restoreRecord(status, message)))

        assertEquals("主系统 user0：结果未确认", history.main)
        assertContains(history.clone, "同步已保留")
        assertFalse("任务未写入数据" in message)
    }

    @Test
    fun partialCloneSyncLeavesMainRestoreUnstartedAndUsesAdmittedUserIds() {
        val output = "RECOVERY_REQUIRED:mode=SYNC_SAFE target=user10 reason=partial_sync checkpoint=/tmp/checkpoint"
        val status = TaskOutcome.status(ShellResult(91, "", output))
        val message = TaskOutcome.restoreMainMessage(status, output, UCloneSettings(mainUserId = 2, cloneUserId = 11))

        assertEquals(TaskStatus.FAILED_FATAL, status)
        assertContains(message, "主系统 user2：仍为 CLONE，未开始还原 MAIN")
        assertContains(message, "分身系统 user11：同步中断，数据可能不完整")
        assertFalse("回滚失败" in message)
    }

    @Test
    fun fastReturnFailureCanReportUnknownOnMainAndProvenSyncOnClone() {
        val settings = UCloneSettings(switchSafetyMode = SwitchSafetyMode.DANGEROUS_FAST)
        val output = """
            DANGEROUS_CLONE_SYNCED:parts=2 items=7 rollback=none
            RECOVERY_REQUIRED:mode=SYNC_FAST rollback=unavailable marker=UNKNOWN
        """.trimIndent()
        val status = TaskOutcome.status(ShellResult(91, output, ""))
        val message = TaskOutcome.restoreMainMessage(status, output, settings)

        assertEquals(TaskStatus.FAILED_FATAL, status)
        assertContains(message, "主系统 user0：还原失败，已标记 UNKNOWN")
        assertContains(message, "分身系统 user10：同步已保留（未回滚）")
        assertContains(message, "没有主系统检查点")
    }

    @Test
    fun permissionWarningsDoNotEraseCompletedDataWrites() {
        val output = """
            WARN_APPOPS_FAILED:CAMERA:allow
            DATA_STATE_COMMITTED=MAIN marker=confirmed
            UCLONE_COPY_PASSES=3 plan=SYNC_SAFE
        """.trimIndent()
        val status = TaskOutcome.status(ShellResult(0, output, ""))
        val message = TaskOutcome.restoreMainMessage(status, output, UCloneSettings())

        assertEquals(TaskStatus.SUCCESS_WITH_WARNINGS, status)
        assertContains(message, "主系统 user0：已恢复 MAIN")
        assertContains(message, "分身系统 user10：分数据已同步")
        assertContains(message, "3 次完整写入")
        assertContains(message, "AppOps 1 项")
    }

    @Test
    fun legacyRollbackWithoutTwoSideEvidenceDoesNotGuessFromCurrentSettings() {
        val status = TaskStatus.ROLLED_BACK
        val old = restoreRecord(status, requireNotNull(TaskOutcome.failureMessage(status)))
        val result = assertNotNull(TaskOutcome.restoreHistoryResult(old))

        assertEquals("主系统：记录为已回滚", result.main)
        assertEquals("分身系统：结果未确认，请查看任务日志", result.clone)
        assertFalse("已自动恢复操作前数据" in result.message())
        assertNull(TaskOutcome.restoreHistoryResult(old.copy(type = TaskType.RESTORE_SNAPSHOT_TO_MAIN)))
        assertNull(TaskOutcome.restoreHistoryResult(old.copy(status = TaskStatus.RUNNING)))
    }

    private fun restoreRecord(status: TaskStatus, message: String) = TaskRecord(
        id = 1L,
        requestId = "restore-request",
        packageName = "com.example.app",
        type = TaskType.RESTORE_SWITCH_MAIN_STATE,
        startedAt = 1L,
        finishedAt = 2L,
        status = status,
        logPath = "/data/adb/uclone/logs/restore.log",
        message = message,
    )

    @Test
    fun failedAutomaticRollbackIsFatal() {
        val result = ShellResult(91, "", "AUTO_ROLLBACK_FAILED originalExit=58")

        assertEquals(TaskStatus.FAILED_FATAL, TaskOutcome.status(result))
    }

    @Test
    fun partialCloneSyncRequiresRecoveryWithoutClaimingRollbackFailure() {
        val output = "RECOVERY_REQUIRED:mode=SYNC_SAFE target=user10 reason=partial_sync"
        val result = ShellResult(91, "", output)

        assertEquals(TaskStatus.FAILED_FATAL, TaskOutcome.status(result))
        assertEquals(
            "分数据同步中断，user10 目标可能不完整；user0 仍保留当前 CLONE 数据，MAIN 还原尚未开始，请重新同步并查看日志",
            TaskOutcome.failureMessage(TaskStatus.FAILED_FATAL, output),
        )
    }

    @Test
    fun syncFastMainRestoreFailureExplainsThatCloneDataReachedUser10() {
        val output = "RECOVERY_REQUIRED:mode=SYNC_FAST rollback=unavailable marker=UNKNOWN"
        val result = ShellResult(91, "", output)

        assertEquals(TaskStatus.FAILED_FATAL, TaskOutcome.status(result))
        assertEquals(
            "当前分数据已同步到 user10，但恢复 MAIN 失败；本次没有本地检查点，user0 状态已标记为未知，请勿启动目标 App，并查看日志",
            TaskOutcome.failureMessage(TaskStatus.FAILED_FATAL, output),
        )
    }

    @Test
    fun discardFastMainRestoreFailureExplainsThatCurrentCloneDataWasDiscarded() {
        val output = "RECOVERY_REQUIRED:mode=DISCARD_FAST rollback=unavailable marker=UNKNOWN"
        val result = ShellResult(91, "", output)

        assertEquals(TaskStatus.FAILED_FATAL, TaskOutcome.status(result))
        assertEquals(
            "当前 user0 分数据已按设置丢弃，但恢复 MAIN 失败；本次没有本地检查点，user0 状态已标记为未知，请勿启动目标 App，并查看日志",
            TaskOutcome.failureMessage(TaskStatus.FAILED_FATAL, output),
        )
    }

    @Test
    fun unixSignalExitIsInterruptedUnlessRollbackFailureIsFatal() {
        assertEquals(TaskStatus.INTERRUPTED, TaskOutcome.status(ShellResult(138, "", "User signal 1")))
        assertEquals(
            TaskStatus.FAILED_FATAL,
            TaskOutcome.status(ShellResult(138, "AUTO_ROLLBACK_FAILED originalExit=58", "")),
        )
    }

    @Test
    fun fatalInstallSyncFailureStillReportsThatThePackageWasPreserved() {
        val output = "AUTO_ROLLBACK_FAILED originalExit=58\nINSTALL_PACKAGE_PRESERVED targetUser=10"
        val result = ShellResult(91, output, "")

        assertEquals(TaskStatus.FAILED_FATAL, TaskOutcome.status(result))
        assertEquals(
            "App 已安装到另一侧，但数据同步和自动回滚未完成；安装结果已保留，请勿启动目标 App，并查看日志",
            TaskOutcome.failureMessage(TaskStatus.FAILED_FATAL, output),
        )
    }

    @Test
    fun forcedTimeoutTerminationIsFatalBecauseRollbackCannotBeConfirmed() {
        val result = ShellResult(124, "", "Timeout termination required SIGKILL after rollback grace period")

        assertEquals(TaskStatus.FAILED_FATAL, TaskOutcome.status(result))
    }

    @Test
    fun permissionWarningsHaveExplicitPartialSuccessStatus() {
        val result = ShellResult(0, "WARN_APPOPS_FAILED:CAMERA:allow", "")

        assertEquals(TaskStatus.SUCCESS_WITH_WARNINGS, TaskOutcome.status(result))
    }

    @Test
    fun appOpsResetAndPersistenceWarningsHaveExplicitPartialSuccessStatus() {
        listOf("WARN_APPOPS_RESET_FAILED", "WARN_APPOPS_WRITE_SETTINGS_FAILED").forEach { warning ->
            val result = ShellResult(0, warning, "")

            assertEquals(TaskStatus.SUCCESS_WITH_WARNINGS, TaskOutcome.status(result))
        }
    }

    @Test
    fun cloneAutoStopWarningsHaveExplicitPartialSuccessStatus() {
        listOf("WARN_STOP_CLONE_REQUEST_FAILED", "WARN_STOP_CLONE_PENDING").forEach { warning ->
            val result = ShellResult(0, warning, "")

            assertEquals(TaskStatus.SUCCESS_WITH_WARNINGS, TaskOutcome.status(result))
        }
    }

    @Test
    fun skippedAutomaticMainRefreshHasExplicitWarningStatus() {
        val result = ShellResult(0, "WARN_MAIN_RETURN_REFRESH_SKIPPED:reason=main_state_not_confirmed", "")

        assertEquals(TaskStatus.SUCCESS_WITH_WARNINGS, TaskOutcome.status(result))
    }

    @Test
    fun installedAppIsPreservedAsPartialSuccessWhenDataSyncFails() {
        val result = ShellResult(
            0,
            "WARN_INSTALL_SYNC_FAILED:targetUser=10:exit=54\nINSTALL_PARTIAL_SUCCESS targetUser=10",
            "",
        )

        assertEquals(TaskStatus.SUCCESS_WITH_WARNINGS, TaskOutcome.status(result))
    }

    @Test
    fun permissionCaptureCompatibilityWarningsNeverBecomeAFileTransactionFailure() {
        val result = ShellResult(0, "WARN_PERMISSION_CAPTURE_APPOPS_COMMAND:user=10", "")

        assertEquals(TaskStatus.SUCCESS_WITH_WARNINGS, TaskOutcome.status(result))
    }
}
