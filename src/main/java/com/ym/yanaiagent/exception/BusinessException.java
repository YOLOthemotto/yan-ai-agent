package com.ym.yanaiagent.exception;

import lombok.Getter;
import org.springframework.http.HttpStatus;

/**
 * 可预期的业务异常，由全局异常处理器转换为客户端错误响应。
 */
@Getter
public class BusinessException extends RuntimeException {

    private final int code;

    private final HttpStatus status;

    public BusinessException(int code, String message) {
        this(code, HttpStatus.BAD_REQUEST, message);
    }

    public BusinessException(ErrorCode errorCode) {
        this(errorCode, errorCode.getMessage());
    }

    public BusinessException(ErrorCode errorCode, String message) {
        this(errorCode.getCode(), errorCode.getStatus(), message);
    }

    private BusinessException(int code, HttpStatus status, String message) {
        super(message);
        this.code = code;
        this.status = status;
    }
}
