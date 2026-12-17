package com.ym.yanaiagent.service.knowledge.model.enums;

import com.baomidou.mybatisplus.annotation.EnumValue;
import com.fasterxml.jackson.annotation.JsonValue;

/**
 * 文档从上传到可检索的生命周期。
 */
public enum KnowledgeDocumentStatus {
    /**
     * 文档正在解析、切片或写入向量库。
     */
    PROCESSING("processing"),
    /**
     * 文档已经完成解析并写入向量库。
     */
    COMPLETED("completed"),
    /**
     * 文档处理失败，错误原因保存在业务记录中。
     */
    FAILED("failed");

    /** 数据库与 API 使用的稳定小写状态值。 */
    @EnumValue
    private final String value;

    /**
     * 将稳定状态值关联到枚举常量。
     *
     * @param value 数据库与 API 使用的状态值
     */
    KnowledgeDocumentStatus(String value) {
        this.value = value;
    }

    /**
     * 返回数据库和 API 使用的状态值。
     *
     * @return 小写状态值
     */
    @JsonValue
    public String value() {
        return value;
    }
}
