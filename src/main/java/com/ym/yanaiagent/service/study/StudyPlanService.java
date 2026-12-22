package com.ym.yanaiagent.service.study;

import com.ym.yanaiagent.service.study.model.dto.StudyGoalInput;
import com.ym.yanaiagent.service.study.model.dto.StudyPlanChange;
import com.ym.yanaiagent.service.study.model.dto.StudyPlanDraft;
import com.ym.yanaiagent.service.study.model.vo.StudyPlanView;

import java.util.List;

/** 学习计划生成、确认及任务操作。 */
public interface StudyPlanService {

    StudyPlanDraft generate(StudyGoalInput goal);

    List<StudyPlanView.Summary> list(int offset, int limit);

    StudyPlanView get(long id);

    StudyPlanView create(StudyPlanDraft draft);

    StudyPlanView edit(long id, StudyPlanChange.Edit change);

    StudyPlanView confirm(long id, StudyPlanChange.Confirm change);

    StudyPlanView changeTask(long id, long itemId, StudyPlanChange.Task change);
}
