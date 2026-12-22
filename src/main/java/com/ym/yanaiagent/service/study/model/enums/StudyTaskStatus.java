package com.ym.yanaiagent.service.study.model.enums;

import com.baomidou.mybatisplus.annotation.EnumValue;
import com.fasterxml.jackson.annotation.JsonValue;

/** 任务的初始、进行中与终止状态。 */
public enum StudyTaskStatus {
    /** 未执行的初始状态。 */
    PENDING("PENDING"),
    /** 已重新安排，仍未结束。 */
    POSTPONED("POSTPONED"),
    /** 用户明确完成任务。 */
    COMPLETED("COMPLETED"),
    /** 用户明确跳过任务，不计为完成。 */
    SKIPPED("SKIPPED");

    @EnumValue
    private final String value;

    StudyTaskStatus(String value) {
        this.value = value;
    }

    /** @return 数据库和 API 共用的稳定值 */
    @JsonValue
    public String value() {
        return value;
    }
}
