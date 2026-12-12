package com.ym.yanaiagent.controller;

import com.ym.yanaiagent.model.dto.chat.ChatRequest;
import com.ym.yanaiagent.model.vo.chat.ChatResponse;
import com.ym.yanaiagent.service.chat.LearningCoachChatService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/v1/chat")
public class ChatController {

    private final LearningCoachChatService chatService;

    public ChatController(LearningCoachChatService chatService) {
        this.chatService = chatService;
    }

    @PostMapping
    public ChatResponse chat(@Valid @RequestBody ChatRequest request) {
        String requestId = UUID.randomUUID().toString();
        String answer = chatService.reply(request.message(), requestId);
        return new ChatResponse(requestId, new ChatResponse.AssistantMessage("assistant", answer));
    }
}
