package com.ym.yanaiagent.service.study.impl;

import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.ym.yanaiagent.exception.BusinessException;
import com.ym.yanaiagent.exception.ChatModelUnavailableException;
import com.ym.yanaiagent.exception.ErrorCode;
import com.ym.yanaiagent.service.study.StudyPlanService;
import com.ym.yanaiagent.service.study.mapper.StudyPlanMapper;
import com.ym.yanaiagent.service.study.model.dto.StudyGoalInput;
import com.ym.yanaiagent.service.study.model.dto.StudyPlanChange;
import com.ym.yanaiagent.service.study.model.dto.StudyPlanDraft;
import com.ym.yanaiagent.service.study.model.entity.StudyRows;
import com.ym.yanaiagent.service.study.model.enums.StudyPlanStatus;
import com.ym.yanaiagent.service.study.model.enums.StudyTaskStatus;
import com.ym.yanaiagent.service.study.model.vo.StudyPlanView;
import jakarta.validation.Validator;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.context.annotation.Profile;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

/** 阶段六的业务边界：模型只生成预览，事务负责持久化明确的用户操作。 */
@Slf4j
@Service
@Profile("session-postgres")
public class StudyPlanServiceImpl implements StudyPlanService {

    private final StudyPlanMapper mapper;
    private final ChatClient chatClient;
    private final Validator validator;
    private final ClassPathResource planPrompt = new ClassPathResource("prompts/study/v1/plan.txt");

    public StudyPlanServiceImpl(StudyPlanMapper mapper, ChatClient.Builder builder, Validator validator) {
        this.mapper = mapper;
        this.chatClient = builder.build();
        this.validator = validator;
    }

    @Override
    public StudyPlanDraft generate(StudyGoalInput goal) {
        validateGoal(goal);
        String requestId = UUID.randomUUID().toString();
        try {
            var outline = chatClient.prompt().system(planPrompt)
                    .user(spec -> spec.text("开始日期：{start}\n截止日期：{end}\n学习目标：{goal}")
                            .param("start", goal.startDate().toString())
                            .param("end", goal.endDate().toString())
                            .param("goal", goal.description()))
                    .call().entity(StudyPlanDraft.Outline.class);
            var draft = new StudyPlanDraft(goal, outline);
            validateDraft(draft);
            return draft;
        } catch (RuntimeException exception) {
            log.warn("Study plan generation failed: requestId={}, exceptionType={}",
                    requestId, exception.getClass().getSimpleName());
            throw new ChatModelUnavailableException(requestId);
        }
    }

    @Override
    public List<StudyPlanView.Summary> list(int offset, int limit) {
        return mapper.listPlans(offset, limit).stream().map(StudyPlanServiceImpl::summary).toList();
    }

    @Override
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public StudyPlanView get(long id) {
        return detail(requirePlan(id));
    }

    @Override
    @Transactional
    public StudyPlanView create(StudyPlanDraft draft) {
        validateDraft(draft);
        long goalId = IdWorker.getId();
        long planId = IdWorker.getId();
        mapper.insertGoal(goalId, draft.goal());
        mapper.insertPlan(planId, goalId, draft.outline().title());
        insertItems(planId, draft);
        return detail(requirePlan(planId));
    }

    @Override
    @Transactional
    public StudyPlanView edit(long id, StudyPlanChange.Edit change) {
        validateDraft(change.draft());
        var plan = requirePlan(id);
        advance(plan, change.version(), StudyPlanStatus.DRAFT, StudyPlanStatus.DRAFT, change.draft().outline().title());
        mapper.updateGoal(plan.goalId(), change.draft().goal());
        mapper.deleteDraftItems(id);
        insertItems(id, change.draft());
        return detail(requirePlan(id));
    }

    @Override
    @Transactional
    public StudyPlanView confirm(long id, StudyPlanChange.Confirm change) {
        advance(requirePlan(id), change.version(), StudyPlanStatus.DRAFT, StudyPlanStatus.CONFIRMED, null);
        return detail(requirePlan(id));
    }

    @Override
    @Transactional
    public StudyPlanView changeTask(long id, long itemId, StudyPlanChange.Task change) {
        var plan = requirePlan(id);
        advance(plan, change.version(), StudyPlanStatus.CONFIRMED, StudyPlanStatus.CONFIRMED, null);
        var item = mapper.findItem(id, itemId);
        if (item == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND_ERROR, "学习任务不存在");
        }
        if (item.status() == StudyTaskStatus.COMPLETED || item.status() == StudyTaskStatus.SKIPPED) {
            throw new BusinessException(ErrorCode.CONFLICT_ERROR, "已完成或已跳过的任务不能再调整");
        }
        LocalDate dueDate = item.dueDate();
        int minutes = item.estimatedMinutes();
        switch (change.status()) {
            case POSTPONED -> {
                if (change.dueDate() == null || !change.dueDate().isAfter(item.dueDate())
                        || change.dueDate().isAfter(plan.endDate())) {
                    throw invalid("延期日期必须晚于当前安排，且不能超过计划截止日期");
                }
                dueDate = change.dueDate();
                if (change.estimatedMinutes() != null) {
                    minutes = change.estimatedMinutes();
                }
            }
            case COMPLETED, SKIPPED -> {
                if (change.dueDate() != null || change.estimatedMinutes() != null) {
                    throw invalid("只有延期可以修改安排日期和预计时长");
                }
                if (change.status() == StudyTaskStatus.COMPLETED && change.actualMinutes() == null) {
                    throw invalid("完成任务时请填写实际学习分钟数");
                }
            }
            case PENDING -> throw invalid("请选择完成、延期或跳过");
        }
        mapper.updateItem(itemId, change.status().value(), dueDate, minutes);
        mapper.insertRecord(IdWorker.getId(), item, change.status().value(), dueDate, minutes, change);
        return detail(requirePlan(id));
    }

    private void validateDraft(StudyPlanDraft draft) {
        if (!validator.validate(draft).isEmpty()) {
            throw invalid("请填写完整的学习目标、计划标题和任务");
        }
        validateGoal(draft.goal());
        if (draft.outline().tasks().stream().anyMatch(task ->
                task.dueDate().isBefore(draft.goal().startDate()) || task.dueDate().isAfter(draft.goal().endDate()))) {
            throw invalid("所有任务日期必须在学习计划的起止日期内");
        }
    }

    private static void validateGoal(StudyGoalInput goal) {
        long days = ChronoUnit.DAYS.between(goal.startDate(), goal.endDate());
        if (days < 0 || days >= 90 || goal.startDate().getYear() < 1 || goal.endDate().getYear() > 9999) {
            throw invalid("请选择有效的学习日期，范围最多 90 天（含首尾）");
        }
    }

    private void insertItems(long planId, StudyPlanDraft draft) {
        int position = 0;
        for (var task : draft.outline().tasks()) {
            mapper.insertItem(IdWorker.getId(), planId, position++, task);
        }
    }

    private StudyRows.Plan requirePlan(long id) {
        var plan = mapper.findPlan(id);
        if (plan == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND_ERROR, "学习计划不存在");
        }
        return plan;
    }

    private void advance(StudyRows.Plan plan, int version, StudyPlanStatus required, StudyPlanStatus next,
                         String title) {
        if (plan.status() != required) {
            throw new BusinessException(ErrorCode.CONFLICT_ERROR, required == StudyPlanStatus.DRAFT
                    ? "计划已确认，不能再修改或确认草案" : "请先确认计划，再操作任务");
        }
        if (mapper.advancePlan(plan.id(), version, required.value(), next.value(), title) != 1) {
            throw new BusinessException(ErrorCode.CONFLICT_ERROR, "计划已变更，请重新加载后再操作");
        }
    }

    private StudyPlanView detail(StudyRows.Plan plan) {
        var items = mapper.findItems(plan.id());
        var records = mapper.findHistory(plan.id());
        var historyByItem = records.stream().collect(Collectors.groupingBy(StudyRows.Entry::itemId));
        var tasks = items.stream().map(item -> new StudyPlanView.Item(Long.toString(item.id()),
                new StudyPlanDraft.Task(item.stage(), item.title(), item.dueDate(), item.estimatedMinutes(), item.acceptance()),
                item.status(), historyByItem.getOrDefault(item.id(), List.of()).stream().map(StudyPlanServiceImpl::entry).toList()))
                .toList();
        int completed = (int) items.stream().filter(item -> item.status() == StudyTaskStatus.COMPLETED).count();
        int skipped = (int) items.stream().filter(item -> item.status() == StudyTaskStatus.SKIPPED).count();
        long actualMinutes = records.stream().map(StudyRows.Entry::actualMinutes).filter(minutes -> minutes != null)
                .mapToLong(Integer::longValue).sum();
        return new StudyPlanView(summary(plan), tasks, new StudyPlanView.Progress(
                items.size(), completed, skipped, items.size() - completed - skipped, actualMinutes));
    }

    private static StudyPlanView.Summary summary(StudyRows.Plan plan) {
        return new StudyPlanView.Summary(Long.toString(plan.id()), plan.title(), plan.status(), plan.version(),
                new StudyGoalInput(plan.description(), plan.startDate(), plan.endDate()));
    }

    private static StudyPlanView.Entry entry(StudyRows.Entry row) {
        return new StudyPlanView.Entry(Long.toString(row.id()), row.previousStatus(), row.status(),
                row.previousDueDate(), row.dueDate(), row.previousEstimatedMinutes(), row.estimatedMinutes(),
                row.actualMinutes(), row.notes(), row.feedback(), row.createdAt());
    }

    private static BusinessException invalid(String message) {
        return new BusinessException(ErrorCode.PARAMS_ERROR, message);
    }
}
