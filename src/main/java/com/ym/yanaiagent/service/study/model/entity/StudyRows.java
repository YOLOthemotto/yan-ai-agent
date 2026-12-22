package com.ym.yanaiagent.service.study.model.entity;

import com.ym.yanaiagent.service.study.model.enums.StudyPlanStatus;
import com.ym.yanaiagent.service.study.model.enums.StudyTaskStatus;

import java.time.LocalDate;
import java.time.OffsetDateTime;

/** MyBatis 查询投影，仅供服务内部使用，长整型 ID 不直接暴露给客户端。 */
public final class StudyRows {

    private StudyRows() {
    }

    /**
     * 计划与其一对一目标的联表视图。
     *
     * @param id 计划雪花 ID
     * @param goalId 内部目标雪花 ID
     * @param title 计划标题
     * @param status 计划当前状态
     * @param version 乐观更新版本号
     * @param description 用户填写的学习目标
     * @param startDate 计划起始日期
     * @param endDate 计划截止日期
     */
    public record Plan(long id, long goalId, String title, StudyPlanStatus status, int version,
                       String description, LocalDate startDate, LocalDate endDate) {
    }

    /**
     * 单个任务的当前状态。
     *
     * @param id 任务雪花 ID
     * @param stage 所属阶段
     * @param title 任务标题
     * @param dueDate 当前安排日期
     * @param estimatedMinutes 当前预计分钟数
     * @param acceptance 验收方式
     * @param status 任务当前状态
     */
    public record Item(long id, String stage, String title, LocalDate dueDate, int estimatedMinutes,
                       String acceptance, StudyTaskStatus status) {
    }

    /**
     * 状态变化及变更前后的安排快照。
     *
     * @param id 学习记录雪花 ID
     * @param itemId 所属任务的雪花 ID
     * @param previousStatus 变更前状态
     * @param status 变更后状态
     * @param previousDueDate 变更前日期
     * @param dueDate 变更后日期
     * @param previousEstimatedMinutes 变更前预计分钟数
     * @param estimatedMinutes 变更后预计分钟数
     * @param actualMinutes 本次实际学习分钟数；未填则为 null
     * @param notes 本次学习笔记；未填则为 null
     * @param feedback 本次学习反馈；未填则为 null
     * @param createdAt 操作记录时间
     */
    public record Entry(long id, long itemId, StudyTaskStatus previousStatus, StudyTaskStatus status,
                        LocalDate previousDueDate, LocalDate dueDate, int previousEstimatedMinutes,
                        int estimatedMinutes, Integer actualMinutes, String notes, String feedback,
                        OffsetDateTime createdAt) {
    }
}
