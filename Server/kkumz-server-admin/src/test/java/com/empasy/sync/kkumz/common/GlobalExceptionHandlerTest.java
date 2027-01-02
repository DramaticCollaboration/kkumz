package com.empasy.sync.kkumz.common;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.context.request.async.AsyncRequestNotUsableException;
import org.springframework.web.context.request.async.AsyncRequestTimeoutException;

import java.io.IOException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class GlobalExceptionHandlerTest {

    private final GlobalExceptionHandler handler = new GlobalExceptionHandler();

    @Test
    void handleAsyncRequestTimeoutReturns204WithoutErrorBody() {
        ResponseEntity<Void> response = handler.handleAsyncRequestTimeout(new AsyncRequestTimeoutException());
        assertEquals(HttpStatus.NO_CONTENT, response.getStatusCode());
        assertNull(response.getBody());
    }

    @Test
    void handleAsyncRequestNotUsableReturns204WithoutErrorBody() {
        ResponseEntity<Void> response = handler.handleAsyncRequestNotUsable(
                new AsyncRequestNotUsableException("client disconnected", new IOException("Broken pipe"))
        );
        assertEquals(HttpStatus.NO_CONTENT, response.getStatusCode());
        assertNull(response.getBody());
    }

    @Test
    void handleExceptionTreatsWrappedAsyncTimeoutAsClientAbort() {
        RuntimeException wrapped = new RuntimeException("sse timeout", new AsyncRequestTimeoutException());
        ResponseEntity<Result<Void>> response = handler.handleException(wrapped);
        assertNull(response);
    }
}
