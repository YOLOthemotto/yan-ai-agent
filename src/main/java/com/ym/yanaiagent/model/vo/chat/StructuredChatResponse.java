package com.ym.yanaiagent.model.vo.chat;

/** 结构化答复及其请求编号。 */
public record StructuredChatResponse(String requestId, StudyBreakdown answer) {
}
