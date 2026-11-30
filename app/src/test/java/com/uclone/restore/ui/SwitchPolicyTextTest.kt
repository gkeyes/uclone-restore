package com.uclone.restore.ui

import com.uclone.restore.model.CloneReturnPlan
import com.uclone.restore.model.CloneSessionPolicy
import com.uclone.restore.model.MainReturnPointPolicy
import com.uclone.restore.model.SwitchSafetyMode
import com.uclone.restore.model.UCloneSettings
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull

class SwitchPolicyTextTest {
    @Test
    fun everyReturnCombinationExplainsItsCopyCountAndWritesInOrder() {
        val settings = UCloneSettings(mainUserId = 2, cloneUserId = 11)
        val fast = settings.copy(switchSafetyMode = SwitchSafetyMode.DANGEROUS_FAST)
        val discard = settings.copy(cloneSessionPolicy = CloneSessionPolicy.DISCARD_ON_MAIN_RETURN)
        val cases = listOf(
            Triple(settings, CloneReturnPlan.SYNC_SAFE, 3),
            Triple(fast, CloneReturnPlan.SYNC_FAST, 2),
            Triple(discard, CloneReturnPlan.DISCARD_SAFE, 2),
            Triple(discard.copy(switchSafetyMode = SwitchSafetyMode.DANGEROUS_FAST), CloneReturnPlan.DISCARD_FAST, 1),
        )

        cases.forEach { (caseSettings, plan, passCount) ->
            val review = SwitchPolicyText.restoreReview(caseSettings)
            assertEquals(plan, review.plan)
            assertContains(review.copyCount, "$passCount 次完整写入")
            assertContains(SwitchPolicyText.planSummary(caseSettings), "$passCount 次完整写入")
            assertContains(SwitchPolicyText.restoreConfirmation(caseSettings), "$passCount 次完整写入")
            assertEquals(RestoreWritePath("还原 MAIN", "固定 MAIN 返回点", "主系统 user2"), review.paths.last())
            assertEquals(!plan.createsCheckpoint, review.dangerous)
            if (plan.syncsCloneUser) {
                assertEquals(2, review.paths.size)
                assertContains(review.paths.first().source, "主系统 user2 当前分数据")
                assertEquals("分身系统 user11", review.paths.first().target)
                assertContains(review.cloneProtection, "不备份分身侧的原数据")
                assertContains(review.failure, "同步失败时不会开始还原 MAIN")
            } else {
                assertEquals(1, review.paths.size)
                assertContains(review.cloneProtection, "不读取或改写分身侧 App 数据")
                assertFalse("分身已同步" in review.failure)
            }
            if (plan.createsCheckpoint) {
                assertContains(requireNotNull(review.preparation), "主系统 user2 当前分数据的临时检查点")
                assertContains(review.mainProtection, "只保护主系统")
                assertContains(review.mainProtection, "不保证进程终止或断电后的恢复")
            } else {
                assertNull(review.preparation)
                assertContains(review.mainProtection, "无法自动回滚")
                assertContains(review.failure, "UNKNOWN")
            }
        }
    }

    @Test
    fun confirmActionsDistinguishEveryPlanAndExplainThatSyncIsNotRolledBack() {
        val settings = UCloneSettings()
        val syncSafe = SwitchPolicyText.restoreReview(settings)
        val syncFast = SwitchPolicyText.restoreReview(settings.copy(switchSafetyMode = SwitchSafetyMode.DANGEROUS_FAST))
        val discard = settings.copy(cloneSessionPolicy = CloneSessionPolicy.DISCARD_ON_MAIN_RETURN)
        val discardSafe = SwitchPolicyText.restoreReview(discard)
        val discardFast = SwitchPolicyText.restoreReview(discard.copy(switchSafetyMode = SwitchSafetyMode.DANGEROUS_FAST))

        assertContains(syncSafe.paths.first().source, "检查点")
        assertFalse("检查点" in syncFast.paths.first().source)
        assertContains(syncSafe.failure, "分身已完成的同步不会撤销")
        assertEquals("同步并还原", syncSafe.confirmLabel)
        assertEquals("快速同步并还原", syncFast.confirmLabel)
        assertEquals("仅还原主系统", discardSafe.confirmLabel)
        assertEquals("仅还原（快速）", discardFast.confirmLabel)
    }

    @Test
    fun switchConfirmationReflectsFixedAndRefreshPolicies() {
        val fixed = SwitchPolicyText.switchToCloneConfirmation(UCloneSettings(), hasMainReturnPoint = true)
        val refresh = SwitchPolicyText.switchToCloneConfirmation(
            UCloneSettings(mainReturnPointPolicy = MainReturnPointPolicy.REFRESH_ON_MAIN_EXIT),
            hasMainReturnPoint = true,
        )

        assertContains(fixed, "保留现有固定 MAIN 返回点")
        assertContains(refresh, "状态已明确确认")
        assertContains(refresh, "保留旧返回点并警告")
    }

    @Test
    fun policyLabelsAreExplicitChoicesRatherThanReadOnlySources() {
        assertEquals("固定保存", SwitchPolicyText.mainReturnLabel(MainReturnPointPolicy.FIXED))
        assertEquals(
            "每次离开 MAIN 时更新",
            SwitchPolicyText.mainReturnLabel(MainReturnPointPolicy.REFRESH_ON_MAIN_EXIT),
        )
        assertEquals(
            "不更新分身系统",
            SwitchPolicyText.cloneSessionLabel(CloneSessionPolicy.DISCARD_ON_MAIN_RETURN),
        )
    }
}
