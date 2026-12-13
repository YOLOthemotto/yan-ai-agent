package com.ym.yanaiagent.exception;

import lombok.Getter;
import org.springframework.http.HttpStatus;

/**
 * 可预期的业务异常，由全局异常处理器转换为带业务错误码的 ProblemDetail。
 */
@Getter
public class BusinessException extends RuntimeException {

    private final ErrorCode errorCode;

    public BusinessException(ErrorCode errorCode) {
        this(errorCode, errorCode.getMessage());
    }

    public BusinessException(ErrorCode errorCode, String message) {
        super(message);
        this.errorCode = errorCode;
    }

    public int getCode() {
        return errorCode.getCode();
    }

    public HttpStatus getStatus() {
        return errorCode.getStatus();
    }
}
