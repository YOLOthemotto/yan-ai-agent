package com.ym.yanaiagent.controller.study;

import com.ym.yanaiagent.common.BaseResponse;
import com.ym.yanaiagent.common.ResultUtils;
import com.ym.yanaiagent.service.study.StudyPlanService;
import com.ym.yanaiagent.service.study.model.dto.StudyGoalInput;
import com.ym.yanaiagent.service.study.model.dto.StudyPlanChange;
import com.ym.yanaiagent.service.study.model.dto.StudyPlanDraft;
import com.ym.yanaiagent.service.study.model.vo.StudyPlanView;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** 学习计划和学习记录 HTTP 接口。 */
@Tag(name = "学习计划")
@RestController
@Profile("session-postgres")
@RequestMapping("/v1/study-plans")
public class StudyPlanController {

    private final StudyPlanService plans;

    public StudyPlanController(StudyPlanService plans) {
        this.plans = plans;
    }

    @Operation(summary = "生成学习计划预览，不写入数据库")
    @PostMapping("/generate")
    public BaseResponse<StudyPlanDraft> generate(@Valid @RequestBody StudyGoalInput goal) {
        return ResultUtils.success(plans.generate(goal));
    }

    @Operation(summary = "列出草案和正式计划")
    @GetMapping
    public BaseResponse<List<StudyPlanView.Summary>> list(
            @RequestParam(defaultValue = "0") @Min(0) int offset,
            @RequestParam(defaultValue = "30") @Min(1) @Max(100) int limit) {
        return ResultUtils.success(plans.list(offset, limit));
    }

    @Operation(summary = "查看计划、任务、进度和历史")
    @GetMapping("/{id}")
    public BaseResponse<StudyPlanView> get(@PathVariable long id) {
        return ResultUtils.success(plans.get(id));
    }

    @Operation(summary = "保存草案，不创建正式计划")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public BaseResponse<StudyPlanView> create(@Valid @RequestBody StudyPlanDraft draft) {
        return ResultUtils.success(plans.create(draft));
    }

    @Operation(summary = "修改未确认草案")
    @PutMapping("/{id}")
    public BaseResponse<StudyPlanView> edit(@PathVariable long id, @Valid @RequestBody StudyPlanChange.Edit change) {
        return ResultUtils.success(plans.edit(id, change));
    }

    @Operation(summary = "确认草案为正式计划")
    @PostMapping("/{id}/confirm")
    public BaseResponse<StudyPlanView> confirm(@PathVariable long id, @Valid @RequestBody StudyPlanChange.Confirm change) {
        return ResultUtils.success(plans.confirm(id, change));
    }

    @Operation(summary = "完成、延期或跳过任务，并记录学习历史")
    @PostMapping("/{id}/items/{itemId}/records")
    public BaseResponse<StudyPlanView> changeTask(@PathVariable long id, @PathVariable long itemId,
                                                  @Valid @RequestBody StudyPlanChange.Task change) {
        return ResultUtils.success(plans.changeTask(id, itemId, change));
    }
}
