package com.empasy.sync.kkumz.common;

import com.empasy.sync.core.i18n.SyncMessageResolver;
import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.HttpMediaTypeNotAcceptableException;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.async.AsyncRequestNotUsableException;
import org.springframework.web.context.request.async.AsyncRequestTimeoutException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import java.io.IOException;
import java.net.http.HttpTimeoutException;
import java.util.concurrent.TimeoutException;

@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(NoResourceFoundException.class)
    public ResponseEntity<?> handleNoResourceFound(NoResourceFoundException e, HttpServletRequest request) {
        log.warn("요청 경로를 찾을 수 없음 (404): {}", e.getResourcePath());
        String accept = request != null ? request.getHeader(HttpHeaders.ACCEPT) : null;
        if (accept != null && !accept.isBlank()
                && !accept.contains("*/*")
                && !accept.toLowerCase().contains("json")) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).build();
        }
        return ResponseEntity.status(HttpStatus.NOT_FOUND)
                .contentType(MediaType.APPLICATION_JSON)
                .body(Result.error(404, SyncMessageResolver.resolve("common.not.found") + ": /" + e.getResourcePath()));
    }

    @ExceptionHandler(HttpMediaTypeNotAcceptableException.class)
    public ResponseEntity<Void> handleMediaTypeNotAcceptable(HttpMediaTypeNotAcceptableException e) {
        log.warn("지원하지 않는 Accept 미디어 타입 요청 차단 (406): {}", e.getMessage());
        return ResponseEntity.status(HttpStatus.NOT_ACCEPTABLE).build();
    }

    @ExceptionHandler(HttpMediaTypeNotSupportedException.class)
    public ResponseEntity<Result<Void>> handleMediaTypeNotSupported(HttpMediaTypeNotSupportedException e) {
        log.warn("지원하지 않는 Content-Type 요청 차단 (415): {}", e.getMessage());
        return ResponseEntity.status(HttpStatus.UNSUPPORTED_MEDIA_TYPE)
                .contentType(MediaType.APPLICATION_JSON)
                .body(Result.error(415, SyncMessageResolver.resolve("common.param.invalid") + ": " + e.getContentType()));
    }

    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public ResponseEntity<Result<Void>> handleMethodNotSupported(HttpRequestMethodNotSupportedException e) {
        log.warn("지원하지 않는 HTTP 메서드 요청 차단 (405): {}", e.getMessage());
        return ResponseEntity.status(HttpStatus.METHOD_NOT_ALLOWED)
                .contentType(MediaType.APPLICATION_JSON)
                .body(Result.error(405, SyncMessageResolver.resolve("common.method.not.allowed") + ": " + e.getMethod()));
    }

    @ExceptionHandler(MissingServletRequestParameterException.class)
    public ResponseEntity<Result<Void>> handleMissingParam(MissingServletRequestParameterException e) {
        log.warn("필수 요청 파라미터 누락 (400): {}", e.getParameterName());
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .contentType(MediaType.APPLICATION_JSON)
                .body(Result.error(400, SyncMessageResolver.resolve("common.param.missing") + ": " + e.getParameterName()));
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<Result<Void>> handleUnreadableBody(HttpMessageNotReadableException e) {
        log.warn("잘못된 요청 본문 형식 (400): {}", e.getMessage());
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .contentType(MediaType.APPLICATION_JSON)
                .body(Result.error(400, SyncMessageResolver.resolve("common.param.invalid")));
    }

    @ExceptionHandler(SecurityException.class)
    public ResponseEntity<Result<Void>> handleSecurityException(SecurityException e) {
        String msg = e.getMessage() != null ? e.getMessage() : SyncMessageResolver.resolve("auth.forbidden");
        if (msg.startsWith("[401]")) {
            String cleanMsg = msg.substring(5).trim();
            log.warn("인증 필요 요청 차단 (401): {}", cleanMsg);
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(Result.error(401, cleanMsg.isEmpty() ? SyncMessageResolver.resolve("auth.login.required") : cleanMsg));
        }
        String cleanMsg = msg.startsWith("[403]") ? msg.substring(5).trim() : msg;
        log.warn("권한 없는 리소스 수정 차단 (403): {}", cleanMsg);
        return ResponseEntity.status(HttpStatus.FORBIDDEN)
                .contentType(MediaType.APPLICATION_JSON)
                .body(Result.error(403, cleanMsg.isEmpty() ? SyncMessageResolver.resolve("auth.forbidden") : cleanMsg));
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<Result<Void>> handleValidation(MethodArgumentNotValidException e) {
        String detail = e.getBindingResult().getFieldErrors().stream()
                .findFirst()
                .map(fe -> fe.getField() + ": " + fe.getDefaultMessage())
                .orElse(SyncMessageResolver.resolve("common.param.invalid"));
        log.warn("요청 유효성 검증 실패: {}", detail);
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .contentType(MediaType.APPLICATION_JSON)
                .body(Result.error(400, detail));
    }

    @ExceptionHandler(RemoteBusinessException.class)
    public ResponseEntity<Result<Void>> handleRemoteBusinessException(RemoteBusinessException e) {
        int status = e.getHttpStatus();
        log.warn("원격 비즈니스 예외 전파 ({}): {}", status, e.getMessage());
        return ResponseEntity.status(status)
                .contentType(MediaType.APPLICATION_JSON)
                .body(Result.error(status, e.getMessage() != null ? e.getMessage() : SyncMessageResolver.resolve("common.param.invalid")));
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<Result<Void>> handleIllegalArgument(IllegalArgumentException e) {
        String msg = e.getMessage() != null ? e.getMessage() : SyncMessageResolver.resolve("common.param.invalid");
        if (msg.startsWith("[404]")) {
            String cleanMsg = msg.substring(5).trim();
            log.warn("요청 리소스를 찾을 수 없음 (404): {}", cleanMsg);
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(Result.error(404, cleanMsg.isEmpty() ? SyncMessageResolver.resolve("common.not.found") : cleanMsg));
        }
        log.warn("잘못된 요청 파라미터: {}", msg);
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .contentType(MediaType.APPLICATION_JSON)
                .body(Result.error(400, msg));
    }

    @ExceptionHandler(LlmGatewayException.class)
    public ResponseEntity<Result<Void>> handleLlmGatewayException(LlmGatewayException e) {
        if (hasTimeoutCause(e)) {
            log.warn("외부 AI 게이트웨이 응답 시간 초과 (504): {}", e.getMessage());
            String timeoutMsg = resolveMessageWithFallback(
                    "kkumz.ai.timeout",
                    "AI 응답 생성 시간이 초과되었습니다. 잠시 후 다시 시도해 주세요."
            );
            return ResponseEntity.status(HttpStatus.GATEWAY_TIMEOUT)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(Result.error(504, timeoutMsg));
        }
        if (e.getHttpStatus() == HttpStatus.BAD_REQUEST.value()) {
            log.warn("AI 보안 정책 가드레일 차단 (400): {}", e.getMessage());
            String blockedMsg = resolveMessageWithFallback(
                    "kkumz.ai.policy.blocked",
                    "요청 내용에 보안 정책상 허용되지 않는 표현이 포함되어 처리할 수 없습니다. 정상적인 질문으로 다시 시도해 주세요."
            );
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(Result.error(400, blockedMsg));
        }
        log.error("LLM 게이트웨이 연동 오류 (502): {}", e.getMessage(), e);
        String gatewayMsg = resolveMessageWithFallback(
                "kkumz.ai.gateway.error",
                "AI 생성 서버와의 통신 중 일시적인 오류가 발생했습니다. 잠시 후 다시 시도해 주세요."
        );
        return ResponseEntity.status(HttpStatus.BAD_GATEWAY)
                .contentType(MediaType.APPLICATION_JSON)
                .body(Result.error(502, gatewayMsg));
    }

    @ExceptionHandler(IllegalStateException.class)
    public ResponseEntity<Result<Void>> handleIllegalState(IllegalStateException e) {
        if (hasTimeoutCause(e)) {
            log.warn("외부 AI 게이트웨이 응답 시간 초과 (504): {}", e.getMessage());
            String timeoutMsg = resolveMessageWithFallback(
                    "kkumz.ai.timeout",
                    "AI 응답 생성 시간이 초과되었습니다. 잠시 후 다시 시도해 주세요."
            );
            return ResponseEntity.status(HttpStatus.GATEWAY_TIMEOUT)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(Result.error(504, timeoutMsg));
        }
        log.error("서버 상태 처리 중 오류 발생", e);
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .contentType(MediaType.APPLICATION_JSON)
                .body(Result.error(500, SyncMessageResolver.resolve("common.internal.error")));
    }

    @ExceptionHandler(AsyncRequestTimeoutException.class)
    public ResponseEntity<Void> handleAsyncRequestTimeout(AsyncRequestTimeoutException e) {
        log.debug("비동기 스트리밍 요청 타임아웃 정상 종료 (204): {}", e.getMessage());
        return ResponseEntity.noContent().build();
    }

    @ExceptionHandler(AsyncRequestNotUsableException.class)
    public ResponseEntity<Void> handleAsyncRequestNotUsable(AsyncRequestNotUsableException e) {
        log.debug("비동기 클라이언트 연결 종료로 스트리밍 정상 중단: {}", e.getMessage());
        return ResponseEntity.noContent().build();
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<Result<Void>> handleException(Exception e) {
        if (isClientAbortCause(e)) {
            log.debug("클라이언트 연결 종료로 응답 전송 중단: {}", e.getMessage());
            return null;
        }
        if (hasTimeoutCause(e)) {
            log.warn("요청 처리 중 외부 응답 시간 초과 (504): {}", e.getMessage());
            String timeoutMsg = resolveMessageWithFallback(
                    "kkumz.ai.timeout",
                    "AI 응답 생성 시간이 초과되었습니다. 잠시 후 다시 시도해 주세요."
            );
            return ResponseEntity.status(HttpStatus.GATEWAY_TIMEOUT)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(Result.error(504, timeoutMsg));
        }
        log.error("서버 처리 중 오류 발생", e);
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .contentType(MediaType.APPLICATION_JSON)
                .body(Result.error(500, SyncMessageResolver.resolve("common.internal.error")));
    }

    private boolean isClientAbortCause(Throwable throwable) {
        Throwable current = throwable;
        int depth = 0;
        while (current != null && depth < 12) {
            if (current instanceof AsyncRequestNotUsableException || current instanceof AsyncRequestTimeoutException) {
                return true;
            }
            String simpleName = current.getClass().getSimpleName();
            if ("ClientAbortException".equals(simpleName)) {
                return true;
            }
            if (current instanceof IOException) {
                String msg = current.getMessage();
                if (msg != null) {
                    String lower = msg.toLowerCase();
                    if (lower.contains("broken pipe") || lower.contains("connection reset by peer")) {
                        return true;
                    }
                }
            }
            current = current.getCause();
            depth++;
        }
        return false;
    }

    private boolean hasTimeoutCause(Throwable throwable) {
        Throwable current = throwable;
        int depth = 0;
        while (current != null && depth < 12) {
            if (current instanceof HttpTimeoutException || current instanceof TimeoutException) {
                return true;
            }
            String m = current.getMessage();
            if (m != null && m.toLowerCase().contains("timed out")) {
                return true;
            }
            current = current.getCause();
            depth++;
        }
        return false;
    }

    private String resolveMessageWithFallback(String code, String fallback) {
        String resolved = SyncMessageResolver.resolve(code);
        return (resolved == null || resolved.isBlank() || resolved.equals(code)) ? fallback : resolved;
    }
}
