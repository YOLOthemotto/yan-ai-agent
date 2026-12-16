package com.ym.yanaiagent.service.conversation.model.enums;

import com.baomidou.mybatisplus.annotation.EnumValue;

import com.fasterxml.jackson.annotation.JsonValue;

/**
 * 会话业务状态，与 conversations.status 字段保存值保持一致。
 */
public enum ConversationStatus {
    /** 正常显示并可继续对话的会话。 */
    ACTIVE("active"),
    /** 已归档、暂不作为活跃会话展示的会话。 */
    ARCHIVED("archived");

    @EnumValue
    private final String value;

    ConversationStatus(String value) {
        this.value = value;
    }

    /**
     * 返回数据库中持久化的状态值。
     *
     * @return 小写状态字符串
     */
    @JsonValue
    public String value() {
        return value;
    }

    /**
     * 根据数据库或 API 使用的字符串查找会话状态。
     *
     * @param value 持久化状态值
     * @return 匹配的会话状态
     * @throws IllegalArgumentException 找不到对应状态时抛出
     */
    public static ConversationStatus fromValue(String value) {
        for (ConversationStatus status : values()) {
            if (status.value.equals(value)) {
                return status;
            }
        }
        throw new IllegalArgumentException("Unknown conversation status: " + value);
    }
}
