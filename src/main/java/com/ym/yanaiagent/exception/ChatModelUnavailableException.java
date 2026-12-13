package com.ym.yanaiagent.exception;

import lombok.Getter;

/**
 * 模型调用失败时携带统一业务错误码和原始请求编号的异常。
 */
@Getter
public class ChatModelUnavailableException extends BusinessException {

    private final String requestId;

    public ChatModelUnavailableException(String requestId) {
        super(ErrorCode.AI_SERVICE_ERROR, "AI 服务暂时无法响应，请稍后重试。");
        this.requestId = requestId;
    }
}
