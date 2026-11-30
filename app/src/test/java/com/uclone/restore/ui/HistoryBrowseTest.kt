package com.uclone.restore.ui

import com.uclone.restore.model.TaskRecord
import com.uclone.restore.model.TaskStage
import com.uclone.restore.model.TaskStatus
import com.uclone.restore.model.TaskType
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class HistoryBrowseTest {
    @Test
    fun allKeepsEveryStatusAndResultFiltersAreDisjoint() {
        val states = TaskStatus.entries
        fun matching(filter: HistoryResultFilter) = states.filter(filter::matches).toSet()

        assertEquals(states.toSet(), matching(HistoryResultFilter.ALL))
        assertEquals(setOf(TaskStatus.SUCCESS), matching(HistoryResultFilter.COMPLETED))
        assertEquals(setOf(TaskStatus.SUCCESS_WITH_WARNINGS), matching(HistoryResultFilter.WARNINGS))
        assertEquals(
            setOf(TaskStatus.FAILED, TaskStatus.FAILED_FATAL, TaskStatus.ROLLED_BACK, TaskStatus.INTERRUPTED),
            matching(HistoryResultFilter.FAILED_OR_ROLLED_BACK),
        )
        for (status in states) {
            val specialisedCount = HistoryResultFilter.entries.count { it != HistoryResultFilter.ALL && it.matches(status) }
            assertEquals(if (status.isTerminal) 1 else 0, specialisedCount, status.name)
        }
    }

    @Test
    fun currentStageUsesOnlyReportedStageOrActualTaskStatus() {
        val running = task(8, TaskStatus.RUNNING)
        assertEquals(TaskStage.RESTORE_DATA.displayLabel, historyActivePhase(running.copy(currentStage = TaskStage.RESTORE_DATA)))
        assertEquals("暂未报告", historyActivePhase(running))
        assertEquals("等待任务开始", historyActivePhase(running.copy(status = TaskStatus.ACCEPTED)))
        assertEquals(TaskStage.AUTO_ROLLBACK.displayLabel, historyActivePhase(running.copy(status = TaskStatus.AUTO_ROLLING_BACK)))
        assertEquals(TaskStage.AUTO_ROLLBACK.displayLabel, historyActivePhase(running.copy(currentStage = TaskStage.AUTO_ROLLBACK)))
        TaskStatus.entries.filter { it.isTerminal }.forEach {
            assertNull(historyActivePhase(running.copy(status = it, currentStage = TaskStage.AUTO_ROLLBACK)))
        }
    }

    @Test
    fun historyEntryFindsExactIdWithOneHeaderAndHandlesMissingRecords() {
        val earlier = task(18, TaskStatus.ROLLED_BACK)
        val target = task(20, TaskStatus.SUCCESS_WITH_WARNINGS)
        val records = listOf(target, earlier)
        assertEquals(1, historyTaskItemIndex(records, target.id))
        assertEquals(2, historyTaskItemIndex(records, earlier.id))
        assertEquals(2, historyTaskItemIndex(listOf(task(21, TaskStatus.RUNNING)) + records, target.id))
        assertNull(historyTaskItemIndex(records, null))
        assertNull(historyTaskItemIndex(records, 0))
        assertNull(historyTaskItemIndex(emptyList(), target.id))
        assertNull(historyTaskItemIndex(records.filter { HistoryResultFilter.COMPLETED.matches(it.status) }, target.id))
    }

    private fun task(id: Long, status: TaskStatus) = TaskRecord(
        id = id,
        requestId = "history-$id",
        packageName = "com.example.app",
        type = TaskType.RESTORE_SWITCH_MAIN_STATE,
        startedAt = 1000L,
        finishedAt = if (status.isTerminal) 2000L else null,
        status = status,
        logPath = "",
        message = "",
    )
}
