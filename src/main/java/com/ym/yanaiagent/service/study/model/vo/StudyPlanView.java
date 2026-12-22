package com.ym.yanaiagent.service.study.model.vo;

import com.ym.yanaiagent.service.study.model.dto.StudyGoalInput;
import com.ym.yanaiagent.service.study.model.dto.StudyPlanDraft;
import com.ym.yanaiagent.service.study.model.enums.StudyPlanStatus;
import com.ym.yanaiagent.service.study.model.enums.StudyTaskStatus;
import io.swagger.v3.oas.annotations.media.Schema;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;

/**
 * 计划详情，包括计划元数据、任务和已记录的进度。
 *
 * @param plan 计划元数据
 * @param tasks 当前任务及历史，按阶段和日期浏览
 * @param progress 根据持久化业务状态计算的进度
 */
public record StudyPlanView(
        @Schema(description = "计划元数据") Summary plan,
        @Schema(description = "任务及历史") List<Item> tasks,
        @Schema(description = "计划进度") Progress progress) {

    /**
     * 计划列表和详情共用的元数据。
     *
     * @param id 字符串形式的计划雪花 ID
     * @param title 计划标题
     * @param status 草案或已确认
     * @param version 客户端下次写操作需要提交的版本
     * @param goal 学习目标和日期范围
     */
    public record Summary(
            @Schema(description = "计划雪花 ID") String id,
            @Schema(description = "计划标题") String title,
            @Schema(description = "计划状态") StudyPlanStatus status,
            @Schema(description = "并发更新版本") int version,
            @Schema(description = "学习目标和日期范围") StudyGoalInput goal) {
    }

    /**
     * 单个任务及其追踪记录。
     *
     * @param id 字符串形式的任务雪花 ID
     * @param task 当前任务安排
     * @param status 当前状态
     * @param history 按写入顺序排列的历史
     */
    public record Item(
            @Schema(description = "任务雪花 ID") String id,
            @Schema(description = "当前任务安排") StudyPlanDraft.Task task,
            @Schema(description = "任务状态") StudyTaskStatus status,
            @Schema(description = "任务操作历史") List<Entry> history) {
    }

    /**
     * 一次任务操作对应的学习记录。
     *
     * @param id 字符串形式的记录雪花 ID
     * @param previousStatus 操作前状态
     * @param status 操作后状态
     * @param previousDueDate 操作前日期
     * @param dueDate 操作后日期
     * @param previousEstimatedMinutes 操作前预计分钟数
     * @param estimatedMinutes 操作后预计分钟数
     * @param actualMinutes 本次实际学习分钟数；未记录时为 null
     * @param notes 本次学习笔记；未填时为 null
     * @param feedback 本次学习反馈；未填时为 null
     * @param createdAt 记录时间
     */
    public record Entry(
            @Schema(description = "记录雪花 ID") String id,
            @Schema(description = "操作前状态") StudyTaskStatus previousStatus,
            @Schema(description = "操作后状态") StudyTaskStatus status,
            @Schema(description = "操作前日期") LocalDate previousDueDate,
            @Schema(description = "操作后日期") LocalDate dueDate,
            @Schema(description = "操作前预计分钟数") int previousEstimatedMinutes,
            @Schema(description = "操作后预计分钟数") int estimatedMinutes,
            @Schema(description = "本次学习分钟数") Integer actualMinutes,
            @Schema(description = "学习笔记") String notes,
            @Schema(description = "学习反馈") String feedback,
            @Schema(description = "记录时间") OffsetDateTime createdAt) {
    }

    /**
     * 进度由当前状态和实际记录计算，跳过不算完成。
     *
     * @param total 计划任务总数
     * @param completed 已完成任务数
     * @param skipped 已跳过任务数
     * @param remaining 尚未结束的任务数，含延期
     * @param actualMinutes 全部记录的实际学习分钟数
     */
    public record Progress(
            @Schema(description = "任务总数") int total,
            @Schema(description = "已完成数") int completed,
            @Schema(description = "已跳过数") int skipped,
            @Schema(description = "未结束数（含延期）") int remaining,
            @Schema(description = "实际学习总分钟数") long actualMinutes) {
    }
}
