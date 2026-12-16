package com.ym.yanaiagent.model.enums;

import com.baomidou.mybatisplus.annotation.EnumValue;

import com.fasterxml.jackson.annotation.JsonValue;

/**
 * 业务消息参与方，与 messages.role 字段保存值保持一致。
 */
public enum MessageRole {
    /** 用户发送的消息。 */
    USER("user"),
    /** AI 助手生成的消息。 */
    ASSISTANT("assistant");

    @EnumValue
    private final String value;

    MessageRole(String value) {
        this.value = value;
    }

    /**
     * 返回数据库中持久化的角色值。
     *
     * @return 小写角色字符串
     */
    @JsonValue
    public String value() {
        return value;
    }

    /**
     * 根据数据库或 API 使用的字符串查找角色。
     *
     * @param value 持久化角色值
     * @return 匹配的消息角色
     * @throws IllegalArgumentException 找不到对应角色时抛出
     */
    public static MessageRole fromValue(String value) {
        for (MessageRole role : values()) {
            if (role.value.equals(value)) {
                return role;
            }
        }
        throw new IllegalArgumentException("Unknown message role: " + value);
    }
}
