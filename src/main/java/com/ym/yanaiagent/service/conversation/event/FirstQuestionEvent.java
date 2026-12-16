package com.ym.yanaiagent.service.conversation.event;

public record FirstQuestionEvent(Long id, String prompt, String fallback) {
}
