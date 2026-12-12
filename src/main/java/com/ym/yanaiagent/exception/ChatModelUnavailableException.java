package com.ym.yanaiagent.exception;

public class ChatModelUnavailableException extends RuntimeException {

    private final String requestId;

    public ChatModelUnavailableException(String requestId) {
        super("The chat model could not complete the request");
        this.requestId = requestId;
    }

    public String getRequestId() {
        return requestId;
    }
}
