package com.ym.yanaiagent.service.study.mapper;

import com.ym.yanaiagent.service.study.model.dto.StudyGoalInput;
import com.ym.yanaiagent.service.study.model.dto.StudyPlanChange;
import com.ym.yanaiagent.service.study.model.dto.StudyPlanDraft;
import com.ym.yanaiagent.service.study.model.entity.StudyRows;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDate;
import java.util.List;

/** 学习计划聚合的 MyBatis 映射。 */
@Mapper
public interface StudyPlanMapper {

    List<StudyRows.Plan> listPlans(@Param("offset") int offset, @Param("limit") int limit);

    StudyRows.Plan findPlan(@Param("id") long id);

    List<StudyRows.Item> findItems(@Param("planId") long planId);

    StudyRows.Item findItem(@Param("planId") long planId, @Param("itemId") long itemId);

    List<StudyRows.Entry> findHistory(@Param("planId") long planId);

    void insertGoal(@Param("id") long id, @Param("goal") StudyGoalInput goal);

    void insertPlan(@Param("id") long id, @Param("goalId") long goalId, @Param("title") String title);

    void insertItem(@Param("id") long id, @Param("planId") long planId, @Param("position") int position,
                    @Param("task") StudyPlanDraft.Task task);

    int advancePlan(@Param("id") long id, @Param("version") int version, @Param("requiredStatus") String requiredStatus,
                    @Param("newStatus") String newStatus, @Param("title") String title);

    void updateGoal(@Param("id") long id, @Param("goal") StudyGoalInput goal);

    void deleteDraftItems(@Param("planId") long planId);

    void updateItem(@Param("id") long id, @Param("status") String status, @Param("dueDate") LocalDate dueDate,
                    @Param("estimatedMinutes") int estimatedMinutes);

    void insertRecord(@Param("id") long id, @Param("item") StudyRows.Item item, @Param("status") String status,
                      @Param("dueDate") LocalDate dueDate, @Param("estimatedMinutes") int estimatedMinutes,
                      @Param("change") StudyPlanChange.Task change);
}
