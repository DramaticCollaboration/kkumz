package com.empasy.sync.kkumz.common;

/**
 * LLM 게이트웨이(SyncLLM / AgentScope 모델) 호출 실패 또는 응답 파싱 오류를 표현하는 도메인 전용 예외입니다.
 */
public class LlmGatewayException extends IllegalStateException {

    public LlmGatewayException(String message) {
        super(message);
    }

    public LlmGatewayException(String message, Throwable cause) {
        super(message, cause);
    }
}
