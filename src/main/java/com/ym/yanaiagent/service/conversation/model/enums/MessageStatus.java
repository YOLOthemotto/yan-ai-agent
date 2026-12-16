package com.ym.yanaiagent.service.conversation.model.enums;

import com.baomidou.mybatisplus.annotation.EnumValue;

import com.fasterxml.jackson.annotation.JsonValue;

/**
 * 消息生成生命周期状态，与 messages.status 字段保存值保持一致。
 */
public enum MessageStatus {
    /** 消息已创建，模型仍在生成回答。 */
    STREAMING("streaming"),
    /** 消息已正常生成完成。 */
    COMPLETED("completed"),
    /** 模型生成过程发生错误。 */
    FAILED("failed"),
    /** 用户或客户端中断了生成过程。 */
    STOPPED("stopped");

    @EnumValue
    private final String value;

    MessageStatus(String value) {
        this.value = value;
    }

    /**
     * 返回数据库中持久化的生命周期状态值。
     *
     * @return 小写状态字符串
     */
    @JsonValue
    public String value() {
        return value;
    }

    /**
     * 根据数据库或 API 使用的字符串查找消息状态。
     *
     * @param value 持久化状态值
     * @return 匹配的消息状态
     * @throws IllegalArgumentException 找不到对应状态时抛出
     */
    public static MessageStatus fromValue(String value) {
        for (MessageStatus status : values()) {
            if (status.value.equals(value)) {
                return status;
            }
        }
        throw new IllegalArgumentException("Unknown message status: " + value);
    }
}
