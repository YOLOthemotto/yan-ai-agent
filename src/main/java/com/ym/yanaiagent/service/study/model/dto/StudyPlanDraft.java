package com.ym.yanaiagent.service.study.model.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.util.List;

/**
 * 可编辑的计划草案，既可由模型生成，也可由用户填写。
 *
 * @param goal 用户的原始学习目标与日期范围
 * @param outline 计划标题及任务，不包含状态或持久化 ID
 */
public record StudyPlanDraft(
        @Schema(description = "学习目标") @NotNull @Valid StudyGoalInput goal,
        @Schema(description = "计划内容") @NotNull @Valid Outline outline) {

    /**
     * Spring AI .entity() 映射的结构化输出仅包含计划内容。
     *
     * @param title 计划标题
     * @param tasks 任务清单
     */
    public record Outline(
            @Schema(description = "计划标题") @NotBlank @Size(max = 120) String title,
            @Schema(description = "计划任务") @NotEmpty @Size(max = 120) List<@NotNull @Valid Task> tasks) {
    }

    /**
     * 可安排到某天的最小学习任务。
     *
     * @param stage 任务所属学习阶段
     * @param title 学习动作
     * @param dueDate 任务日期
     * @param estimatedMinutes 预计学习分钟数
     * @param acceptance 可验证的验收方式
     */
    public record Task(
            @Schema(description = "所属学习阶段") @NotBlank @Size(max = 80) String stage,
            @Schema(description = "任务标题") @NotBlank @Size(max = 160) String title,
            @Schema(description = "任务日期") @NotNull LocalDate dueDate,
            @Schema(description = "预计分钟数") @NotNull @Min(1) @Max(720) Integer estimatedMinutes,
            @Schema(description = "验收方式") @NotBlank @Size(max = 500) String acceptance) {
    }
}
