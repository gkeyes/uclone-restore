package com.uclone.restore.sync

import com.uclone.restore.model.CloneReturnPlan
import com.uclone.restore.model.TaskRecord
import com.uclone.restore.model.TaskStatus
import com.uclone.restore.model.TaskType
import com.uclone.restore.model.UCloneSettings
import com.uclone.restore.model.cloneReturnPlan
import com.uclone.restore.root.ShellResult

internal data class RestoreSideResult(val main: String, val clone: String, val details: String) {
    fun message(): String = listOf(main, clone, details).filter(String::isNotBlank).joinToString("；")
}

internal object TaskOutcome {
    fun status(result: ShellResult): TaskStatus {
        val output = result.stderr + "\n" + result.stdout
        return when {
            "RECOVERY_REQUIRED:" in output -> TaskStatus.FAILED_FATAL
            "AUTO_ROLLBACK_FAILED" in output -> TaskStatus.FAILED_FATAL
            "Timeout termination required SIGKILL" in output -> TaskStatus.FAILED_FATAL
            "INSTALL_PARTIAL_SUCCESS" in output -> TaskStatus.SUCCESS_WITH_WARNINGS
            "AUTO_ROLLBACK_SUCCESS" in output -> TaskStatus.ROLLED_BACK
            result.isSuccess && PERMISSION_WARNING_MARKERS.any(output::contains) -> TaskStatus.SUCCESS_WITH_WARNINGS
            result.isSuccess -> TaskStatus.SUCCESS
            result.exitCode in UNIX_SIGNAL_EXIT_CODES -> TaskStatus.INTERRUPTED
            else -> TaskStatus.FAILED
        }
    }

    fun failureMessage(status: TaskStatus, output: String = ""): String? = when {
        status == TaskStatus.FAILED_FATAL && "INSTALL_PACKAGE_PRESERVED" in output ->
            "App 已安装到另一侧，但数据同步和自动回滚未完成；安装结果已保留，请勿启动目标 App，并查看日志"
        status == TaskStatus.FAILED_FATAL &&
            "RECOVERY_REQUIRED:" in output &&
            "target=user10" in output &&
            "reason=partial_sync" in output ->
            "分数据同步中断，user10 目标可能不完整；user0 仍保留当前 CLONE 数据，MAIN 还原尚未开始，请重新同步并查看日志"
        status == TaskStatus.FAILED_FATAL &&
            "RECOVERY_REQUIRED:mode=SYNC_FAST" in output &&
            "rollback=unavailable" in output ->
            "当前分数据已同步到 user10，但恢复 MAIN 失败；本次没有本地检查点，user0 状态已标记为未知，请勿启动目标 App，并查看日志"
        status == TaskStatus.FAILED_FATAL &&
            "RECOVERY_REQUIRED:mode=DISCARD_FAST" in output &&
            "rollback=unavailable" in output ->
            "当前 user0 分数据已按设置丢弃，但恢复 MAIN 失败；本次没有本地检查点，user0 状态已标记为未知，请勿启动目标 App，并查看日志"
        status == TaskStatus.FAILED_FATAL &&
            "RECOVERY_REQUIRED:mode=DANGEROUS_FAST" in output &&
            "rollback=unavailable" in output ->
            "危险快速返回在恢复 MAIN 时失败；本次没有本地检查点，user0 状态已标记为未知，请勿启动目标 App，并查看日志"
        status == TaskStatus.ROLLED_BACK -> "操作失败，已自动恢复操作前数据"
        status == TaskStatus.FAILED_FATAL -> "操作失败且自动回滚失败，请勿启动目标 App，并查看日志"
        else -> null
    }

    /** Formats only RESTORE_SWITCH_MAIN_STATE. The caller supplies the task's admitted settings. */
    fun restoreMainMessage(
        status: TaskStatus,
        output: String,
        acceptedSettings: UCloneSettings,
        outputTruncated: Boolean = false,
        fallbackFailure: () -> String = { "请查看任务日志" },
    ): String {
        val plan = acceptedSettings.cloneReturnPlan()
        val lines = output.lineSequence().map(String::trimEnd)
        fun hasMarker(marker: String): Boolean = lines.any { line ->
            line == marker || line.startsWith(if (marker.endsWith(':')) marker else "$marker ")
        }

        val completed = status.isSuccessful && hasMarker("UCLONE_COPY_PASSES=${plan.copyPasses} plan=${plan.name}")
        val mainCommitted = status.isSuccessful && (completed || hasMarker("DATA_STATE_COMMITTED=MAIN marker=confirmed"))
        val mainRolledBack = status == TaskStatus.ROLLED_BACK && plan.createsCheckpoint && hasMarker("AUTO_ROLLBACK_SUCCESS")
        val rollbackFailed = status == TaskStatus.FAILED_FATAL && plan.createsCheckpoint && hasMarker("AUTO_ROLLBACK_FAILED")
        val fastMainFailed = status == TaskStatus.FAILED_FATAL && !plan.createsCheckpoint &&
            hasMarker("RECOVERY_REQUIRED:mode=${plan.name} rollback=unavailable marker=UNKNOWN")
        // The existing script uses the literal target=user10 even when a different clone ID is configured.
        val partialCloneSync = status == TaskStatus.FAILED_FATAL && plan.syncsCloneUser &&
            hasMarker("RECOVERY_REQUIRED:mode=${plan.name} target=user10 reason=partial_sync")
        val cloneSynced = when (plan) {
            CloneReturnPlan.SYNC_SAFE -> completed || hasMarker("SAFE_CLONE_CHECKPOINT_SYNCED:")
            CloneReturnPlan.SYNC_FAST -> completed || hasMarker("DANGEROUS_CLONE_SYNCED:")
            CloneReturnPlan.DISCARD_SAFE, CloneReturnPlan.DISCARD_FAST -> false
        }

        val main = when {
            partialCloneSync -> "仍为 CLONE，未开始还原 MAIN"
            mainRolledBack -> "已回滚至操作前的 CLONE"
            rollbackFailed -> "自动回滚失败，需核查"
            fastMainFailed -> "还原失败，已标记 UNKNOWN"
            mainCommitted -> "已恢复 MAIN"
            else -> "结果未确认"
        }
        val clone = when {
            !plan.syncsCloneUser -> "App 数据未写入"
            partialCloneSync -> "同步中断，数据可能不完整"
            cloneSynced && !status.isSuccessful -> "同步已保留（未回滚）"
            cloneSynced -> "分数据已同步"
            else -> "同步结果未确认"
        }
        val details = buildList {
            when {
                partialCloneSync -> add("请先核查分身数据和任务日志")
                mainRolledBack -> add("MAIN 还原失败，主系统已自动回滚；请查看任务日志")
                fastMainFailed -> add("没有主系统检查点，请勿启动目标 App，并查看任务日志")
                status == TaskStatus.FAILED_FATAL -> add("请勿启动目标 App，并查看任务日志")
                status == TaskStatus.ROLLED_BACK -> add("回滚证据不完整，请查看任务日志")
                status.isSuccessful -> {
                    add(if (completed) "${plan.copyPasses} 次完整写入" else "计划 ${plan.copyPasses} 次完整写入")
                    // Keep existing warning details without reusing its generic plan-completion sentence.
                    val warnings = TaskResultMessages.successMessage(lines.filter { it.startsWith("WARN_") }.joinToString("\n"))
                        .removePrefix("完成").trimStart('，')
                    if (warnings.isNotBlank()) add(warnings)
                    if (!mainCommitted || (plan.syncsCloneUser && !cloneSynced)) add("证据不完整，请查看任务日志")
                }
                // The generic errors describe a single write target; don't claim no writes after a clone sync.
                cloneSynced || (outputTruncated && plan.syncsCloneUser) -> add("MAIN 还原未确认，请查看任务日志")
                else -> add(fallbackFailure())
            }
            if (outputTruncated) add("运行输出过长，完整内容请查看任务日志")
        }.joinToString("；")
        return RestoreSideResult(
            main = "主系统 user${acceptedSettings.mainUserId}：$main",
            clone = "分身系统 user${acceptedSettings.cloneUserId}：$clone",
            details = details,
        ).message()
    }

    fun restoreHistoryResult(task: TaskRecord): RestoreSideResult? {
        if (task.type != TaskType.RESTORE_SWITCH_MAIN_STATE || !task.status.isTerminal) return null
        // Existing records store result prose but not the admitted settings or execution log markers.
        // Read the explicit two-side text produced above without accessing logs or today's settings.
        val parts = task.message.split('；', limit = 3)
        if (parts.size >= 2 && parts[0].startsWith("主系统 user") && parts[1].startsWith("分身系统 user")) {
            return RestoreSideResult(parts[0], parts[1], parts.getOrElse(2) { "" })
        }
        val main = when {
            task.status == TaskStatus.ROLLED_BACK -> "主系统：记录为已回滚"
            task.status.isSuccessful -> "主系统：记录为已完成"
            else -> "主系统：结果未确认"
        }
        val existingDetail = if (task.message == failureMessage(TaskStatus.ROLLED_BACK)) {
            "原记录未区分两侧结果，不能确认分身侧是否已同步。"
        } else {
            task.message
        }
        return RestoreSideResult(main, "分身系统：结果未确认，请查看任务日志", existingDetail)
    }

    private val PERMISSION_WARNING_MARKERS = listOf(
        "WARN_REVOKE_FAILED:",
        "WARN_GRANT_FAILED:",
        "WARN_APPOPS_",
        "WARN_PERMISSION_",
        "WARN_INSTALL_",
        "WARN_STOP_CLONE_",
        "WARN_STATE_BACKUP_",
        "WARN_MAIN_RETURN_",
        "WARN_DATA_STATE_",
        "WARN_CLONE_ROLLBACK_",
        "WARN_TRANSACTION_UNDO_",
    )

    private val UNIX_SIGNAL_EXIT_CODES = 129..192
}
