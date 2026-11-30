package com.uclone.restore.ui

import com.uclone.restore.model.CloneReturnPlan
import com.uclone.restore.model.CloneSessionPolicy
import com.uclone.restore.model.MainReturnPointPolicy
import com.uclone.restore.model.SwitchSafetyMode
import com.uclone.restore.model.UCloneSettings
import com.uclone.restore.model.cloneReturnPlan

internal data class RestoreWritePath(val title: String, val source: String, val target: String)

internal data class RestoreReviewText(
    val plan: CloneReturnPlan,
    val paths: List<RestoreWritePath>,
    val preparation: String?,
    val mainProtection: String,
    val cloneProtection: String,
    val failure: String,
    val confirmLabel: String,
) {
    val dangerous: Boolean get() = !plan.createsCheckpoint
    val copyCount: String
        get() = if (plan.copyPasses == 1) "仅 1 次完整写入" else "共 ${plan.copyPasses} 次完整写入"
}

internal object SwitchPolicyText {
    fun mainReturnLabel(policy: MainReturnPointPolicy): String = when (policy) {
        MainReturnPointPolicy.FIXED -> "固定保存"
        MainReturnPointPolicy.REFRESH_ON_MAIN_EXIT -> "每次离开 MAIN 时更新"
    }

    fun mainReturnDescription(policy: MainReturnPointPolicy): String = when (policy) {
        MainReturnPointPolicy.FIXED -> "首次切换时建立，之后保持不变；可在 App 详情中手动更新。"
        MainReturnPointPolicy.REFRESH_ON_MAIN_EXIT ->
            "切换前的 MAIN 状态已明确确认时，用本次精确回滚更新返回点；状态未确认时保留旧返回点并给出警告。"
    }

    fun cloneSessionLabel(policy: CloneSessionPolicy): String = when (policy) {
        CloneSessionPolicy.SYNC_TO_CLONE_USER -> "同步到分身系统"
        CloneSessionPolicy.DISCARD_ON_MAIN_RETURN -> "不更新分身系统"
    }

    fun cloneSessionDescription(policy: CloneSessionPolicy, cloneUserId: Int): String = when (policy) {
        CloneSessionPolicy.SYNC_TO_CLONE_USER -> "还原 MAIN 前，把主系统当前分数据同步到分身 user$cloneUserId。"
        CloneSessionPolicy.DISCARD_ON_MAIN_RETURN -> "还原 MAIN 时不读写分身 user$cloneUserId 的 App 数据；主系统当前分数据不会同步到分身。"
    }

    fun safetyLabel(mode: SwitchSafetyMode): String = when (mode) {
        SwitchSafetyMode.SAFE -> "安全保护"
        SwitchSafetyMode.DANGEROUS_FAST -> "危险快速"
    }

    fun safetyDescription(mode: SwitchSafetyMode): String = when (mode) {
        SwitchSafetyMode.SAFE -> "覆盖主系统前保存本次临时检查点；受控失败时可回滚主系统，不保护分身侧原数据。"
        SwitchSafetyMode.DANGEROUS_FAST -> "省去本地检查点；主系统开始写入后若还原失败，将标为 UNKNOWN 并需人工处理。"
    }

    fun planLabel(settings: UCloneSettings): String = when (settings.cloneReturnPlan()) {
        CloneReturnPlan.SYNC_SAFE -> "同步分数据 + 安全保护"
        CloneReturnPlan.SYNC_FAST -> "同步分数据 + 危险快速"
        CloneReturnPlan.DISCARD_SAFE -> "不更新分身 + 安全保护"
        CloneReturnPlan.DISCARD_FAST -> "丢弃当前分数据 + 危险快速"
    }

    fun planSummary(settings: UCloneSettings): String {
        val review = restoreReview(settings)
        val cloneEffect = if (review.plan.syncsCloneUser) {
            "先同步主系统 user${settings.mainUserId} 当前分数据到分身 user${settings.cloneUserId}，再还原 MAIN。"
        } else {
            "仅还原主系统 user${settings.mainUserId} 的 MAIN 数据，不更新分身 user${settings.cloneUserId} 的 App 数据。"
        }
        val protection = if (review.dangerous) "不创建检查点。" else "临时检查点仅保护主系统。"
        return "CLONE → MAIN ${review.copyCount}：$cloneEffect$protection"
    }

    fun restoreConfirmation(settings: UCloneSettings): String = with(restoreReview(settings)) {
        buildList {
            add("${planLabel(settings)} · $copyCount")
            preparation?.let { add(it) }
            paths.forEachIndexed { index, path -> add("${index + 1}. ${path.source} → ${path.target}") }
            add(mainProtection)
            add(cloneProtection)
            add(failure)
        }.joinToString("\n")
    }

    fun restoreReview(settings: UCloneSettings): RestoreReviewText {
        val plan = settings.cloneReturnPlan()
        val main = "主系统 user${settings.mainUserId}"
        val clone = "分身系统 user${settings.cloneUserId}"
        val currentData = "$main 当前分数据（CLONE）"
        val paths = buildList {
            if (plan.syncsCloneUser) {
                val source = if (plan.createsCheckpoint) "$currentData 的检查点" else currentData
                add(RestoreWritePath("同步分数据", source, clone))
            }
            add(RestoreWritePath("还原 MAIN", "固定 MAIN 返回点", main))
        }
        val preparation = if (plan.createsCheckpoint) "写入前先保存 $main 当前分数据的临时检查点。" else null
        val mainProtection = if (plan.createsCheckpoint) {
            "检查点只保护主系统：受控失败时可回滚到操作前的 CLONE。它不保证进程终止或断电后的恢复。"
        } else {
            "不创建临时检查点，主系统无法自动回滚。"
        }
        val cloneProtection = if (plan.syncsCloneUser) {
            "本次会覆盖分身所选 App 数据，不备份分身侧的原数据。"
        } else {
            "本次不读取或改写分身侧 App 数据。还原时原有流程仍可能暂停两侧 App。"
        }
        val syncFailure = if (plan.syncsCloneUser) "同步失败时不会开始还原 MAIN，分身数据可能不完整。" else ""
        val restoreFailure = when (plan) {
            CloneReturnPlan.SYNC_SAFE -> "同步成功后若主系统写入遇到受控失败，可回滚主系统；分身已完成的同步不会撤销。"
            CloneReturnPlan.SYNC_FAST -> "同步成功后若主系统写入失败，已同步的分身数据仍保留，主系统需按 UNKNOWN 状态人工处理。"
            CloneReturnPlan.DISCARD_SAFE -> "还原成功会覆盖主系统当前分数据，并尝试清理临时检查点；受控失败可用它回滚。"
            CloneReturnPlan.DISCARD_FAST -> "直接覆盖主系统当前分数据；开始写入后若失败，主系统需按 UNKNOWN 状态人工处理。"
        }
        val confirmLabel = when (plan) {
            CloneReturnPlan.SYNC_SAFE -> "同步并还原"
            CloneReturnPlan.SYNC_FAST -> "快速同步并还原"
            CloneReturnPlan.DISCARD_SAFE -> "仅还原主系统"
            CloneReturnPlan.DISCARD_FAST -> "仅还原（快速）"
        }
        return RestoreReviewText(
            plan = plan,
            paths = paths,
            preparation = preparation,
            mainProtection = mainProtection,
            cloneProtection = cloneProtection,
            failure = syncFailure + restoreFailure,
            confirmLabel = confirmLabel,
        )
    }

    fun switchToCloneConfirmation(settings: UCloneSettings, hasMainReturnPoint: Boolean): String {
        val returnPoint = when {
            !hasMainReturnPoint -> "会先用 user${settings.mainUserId} 当前 MAIN 数据建立返回点。"
            settings.mainReturnPointPolicy == MainReturnPointPolicy.FIXED -> "会保留现有固定 MAIN 返回点。"
            else -> "若当前 MAIN 状态已明确确认，会用切换前数据更新 MAIN 返回点；否则保留旧返回点并警告。"
        }
        return "$returnPoint\n随后从 user${settings.cloneUserId} 读取当前分数据覆盖 user${settings.mainUserId}。完成后进入 CLONE 状态。"
    }
}
