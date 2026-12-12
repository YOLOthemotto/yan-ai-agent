package com.ym.yanaiagent.model.vo.chat;

public record ChatResponse(String requestId, AssistantMessage message) {

    public record AssistantMessage(String role, String content) {
    }
}
