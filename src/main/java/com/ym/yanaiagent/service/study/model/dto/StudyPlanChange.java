package com.ym.yanaiagent.service.study.model.dto;

import com.ym.yanaiagent.service.study.model.enums.StudyTaskStatus;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

/** 学习计划的显式修改命令。 */
public final class StudyPlanChange {

    private StudyPlanChange() {
    }

    /**
     * 替换尚未确认的草案。
     *
     * @param version 用户编辑时看到的计划版本
     * @param draft 修改后的草案
     */
    public record Edit(@NotNull @PositiveOrZero Integer version, @NotNull @Valid StudyPlanDraft draft) {
    }

    /**
     * 显式确认草案。
     *
     * @param version 用户确认时看到的计划版本
     */
    public record Confirm(@NotNull @PositiveOrZero Integer version) {
    }

    /**
     * 用户对未结束任务执行一次业务操作。
     *
     * @param version 用户操作时看到的计划版本
     * @param status 目标状态：完成、延期或跳过
     * @param dueDate 延期后的新日期；其他操作不得传入
     * @param estimatedMinutes 延期时可调整的预计分钟数；留空保留原值
     * @param actualMinutes 本次实际学习分钟数；完成时必填
     * @param notes 本次学习笔记；可为空
     * @param feedback 本次学习反馈；可为空
     */
    public record Task(
            @NotNull @PositiveOrZero Integer version,
            @NotNull StudyTaskStatus status,
            LocalDate dueDate,
            @Min(1) @Max(720) Integer estimatedMinutes,
            @Min(0) @Max(1440) Integer actualMinutes,
            @Size(max = 2000) String notes,
            @Size(max = 2000) String feedback) {
    }
}
