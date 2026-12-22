package com.ym.yanaiagent.exception;

import lombok.Getter;
import org.springframework.http.HttpStatus;

/**
 * 应用级错误码及其对应的 HTTP 状态。
 */
@Getter
public enum ErrorCode {

    SUCCESS(0, HttpStatus.OK, "ok"),
    PARAMS_ERROR(40000, HttpStatus.BAD_REQUEST, "请求参数错误"),
    NOT_FOUND_ERROR(40400, HttpStatus.NOT_FOUND, "请求数据不存在"),
    FORBIDDEN_ERROR(40300, HttpStatus.FORBIDDEN, "禁止访问"),
    CONFLICT_ERROR(40900, HttpStatus.CONFLICT, "数据状态已变更"),
    OPERATION_ERROR(40001, HttpStatus.BAD_REQUEST, "操作失败"),
    AI_SERVICE_ERROR(50200, HttpStatus.BAD_GATEWAY, "AI 服务暂时不可用"),
    SYSTEM_ERROR(50000, HttpStatus.INTERNAL_SERVER_ERROR, "系统内部异常");

    private final int code;

    private final HttpStatus status;

    private final String message;

    ErrorCode(int code, HttpStatus status, String message) {
        this.code = code;
        this.status = status;
        this.message = message;
    }
}
