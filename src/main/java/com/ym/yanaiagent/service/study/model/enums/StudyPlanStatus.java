package com.ym.yanaiagent.service.study.model.enums;

import com.baomidou.mybatisplus.annotation.EnumValue;
import com.fasterxml.jackson.annotation.JsonValue;

/** 计划从编辑草案到正式执行的生命周期。 */
public enum StudyPlanStatus {
    /** 可编辑，不允许操作任务。 */
    DRAFT("DRAFT"),
    /** 正式计划，只允许通过任务事件推进。 */
    CONFIRMED("CONFIRMED");

    @EnumValue
    private final String value;

    StudyPlanStatus(String value) {
        this.value = value;
    }

    /** @return 数据库和 API 共用的稳定值 */
    @JsonValue
    public String value() {
        return value;
    }
}
