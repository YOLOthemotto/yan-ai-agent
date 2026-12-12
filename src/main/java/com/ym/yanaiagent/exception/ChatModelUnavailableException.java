package com.ym.yanaiagent.exception;

import lombok.Getter;

@Getter
public class ChatModelUnavailableException extends RuntimeException {

    private final String requestId;

    public ChatModelUnavailableException(String requestId) {
        super("The chat model could not complete the request");
        this.requestId = requestId;
    }

}
