package com.ym.yanaiagent.exception;

import lombok.extern.slf4j.Slf4j;
import org.springframework.context.support.DefaultMessageSourceResolvable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.support.MissingServletRequestPartException;

import jakarta.validation.ConstraintViolationException;
import org.springframework.web.context.request.async.AsyncRequestNotUsableException;

import java.util.UUID;

/**
 * 统一处理请求校验、业务异常和未预期的服务错误。
 */
@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ProblemDetail> handleInvalidRequest(MethodArgumentNotValidException exception) {
        String detail = exception.getBindingResult().getFieldErrors().stream()
                .map(DefaultMessageSourceResolvable::getDefaultMessage)
                .filter(StringUtils::hasText)
                .findFirst()
                .orElse("请求参数无效");
        return problem(HttpStatus.BAD_REQUEST, "请求参数无效", detail, newRequestId(),
                ErrorCode.PARAMS_ERROR.getCode());
    }

    @ExceptionHandler(HandlerMethodValidationException.class)
    public ResponseEntity<ProblemDetail> handleMethodValidation(HandlerMethodValidationException exception) {
        String detail = exception.getAllErrors().stream()
                .map(error -> error.getDefaultMessage())
                .filter(StringUtils::hasText)
                .findFirst()
                .orElse("请求参数无效");
        return problem(HttpStatus.BAD_REQUEST, "请求参数无效", detail, newRequestId(),
                ErrorCode.PARAMS_ERROR.getCode());
    }

    @ExceptionHandler(ConstraintViolationException.class)
    public ResponseEntity<ProblemDetail> handleConstraintViolation(ConstraintViolationException exception) {
        String detail = exception.getConstraintViolations().stream()
                .map(violation -> violation.getMessage())
                .filter(StringUtils::hasText)
                .findFirst()
                .orElse("请求参数无效");
        return problem(HttpStatus.BAD_REQUEST, "请求参数无效", detail, newRequestId(),
                ErrorCode.PARAMS_ERROR.getCode());
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ProblemDetail> handleUnreadableRequest(HttpMessageNotReadableException exception) {
        return problem(HttpStatus.BAD_REQUEST, "请求体格式无效", "请求体格式无效或缺少必需字段。",
                newRequestId(), ErrorCode.PARAMS_ERROR.getCode());
    }

    @ExceptionHandler(MissingServletRequestPartException.class)
    public ResponseEntity<ProblemDetail> handleMissingUploadPart(MissingServletRequestPartException exception) {
        return problem(HttpStatus.BAD_REQUEST, "上传文件缺失", "请选择要上传的 PDF、Markdown 或 TXT 文件。",
                newRequestId(), ErrorCode.PARAMS_ERROR.getCode());
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ResponseEntity<ProblemDetail> handleUploadTooLarge(MaxUploadSizeExceededException exception) {
        return problem(HttpStatus.PAYLOAD_TOO_LARGE, "上传文件过大", "文件大小超过 10 MB 限制。",
                newRequestId(), ErrorCode.PARAMS_ERROR.getCode());
    }

    @ExceptionHandler(BusinessException.class)
    public ResponseEntity<ProblemDetail> handleBusinessException(BusinessException exception) {
        return problem(exception.getStatus(), "业务请求失败", exception.getMessage(), newRequestId(),
                exception.getCode());
    }

    @ExceptionHandler(ChatModelUnavailableException.class)
    public ResponseEntity<ProblemDetail> handleChatModelUnavailable(ChatModelUnavailableException exception) {
        return problem(HttpStatus.BAD_GATEWAY, "AI 服务暂时不可用",
                "AI 服务暂时无法响应，请稍后重试。", exception.getRequestId(),
                ErrorCode.AI_SERVICE_ERROR.getCode());
    }

    @ExceptionHandler(AsyncRequestNotUsableException.class)
    public void handleUnusableAsyncResponse() {
        // 异步响应已不可写，不能再向已提交的 SSE 流追加 ProblemDetail。
        log.debug("Async response is no longer writable");
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ProblemDetail> handleUnexpectedException(Exception exception) {
        String requestId = newRequestId();
        log.error("Unexpected request failure: requestId={}, exceptionType={}",
                requestId, exception.getClass().getSimpleName());
        return problem(HttpStatus.INTERNAL_SERVER_ERROR, "系统内部异常", "服务暂时无法处理请求。",
                requestId, ErrorCode.SYSTEM_ERROR.getCode());
    }

    private static ResponseEntity<ProblemDetail> problem(
            HttpStatus status, String title, String detail, String requestId, int code) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail);
        problem.setTitle(title);
        problem.setProperty("requestId", requestId);
        problem.setProperty("code", code);
        return ResponseEntity.status(status).body(problem);
    }

    private static String newRequestId() {
        return UUID.randomUUID().toString();
    }
}
