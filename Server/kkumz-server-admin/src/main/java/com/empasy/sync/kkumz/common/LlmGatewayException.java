package com.empasy.sync.kkumz.common;

import lombok.Getter;

/**
 * LLM 게이트웨이(SyncLLM / AgentScope 모델) 호출 실패 또는 응답 파싱 오류를 표현하는 도메인 전용 예외입니다.
 */
@Getter
public class LlmGatewayException extends IllegalStateException {

    private final int httpStatus;

    public LlmGatewayException(String message) {
        this(0, message, null);
    }

    public LlmGatewayException(int httpStatus, String message) {
        this(httpStatus, message, null);
    }

    public LlmGatewayException(String message, Throwable cause) {
        this(0, message, cause);
    }

    public LlmGatewayException(int httpStatus, String message, Throwable cause) {
        super(message, cause);
        this.httpStatus = httpStatus;
    }
}
