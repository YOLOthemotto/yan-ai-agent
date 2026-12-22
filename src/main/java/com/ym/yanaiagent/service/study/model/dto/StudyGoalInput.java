package com.ym.yanaiagent.service.study.model.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

/**
 * 用户提供的学习目标和日期范围。
 *
 * @param description 学习目标
 * @param startDate 起始日期，包含当天
 * @param endDate 截止日期，包含当天
 */
public record StudyGoalInput(
        @Schema(description = "学习目标") @NotBlank @Size(max = 500) String description,
        @Schema(description = "开始日期") @NotNull LocalDate startDate,
        @Schema(description = "截止日期") @NotNull LocalDate endDate) {
}
