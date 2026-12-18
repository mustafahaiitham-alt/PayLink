package com.paylink.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

class ApiExceptionHandlerTest {

    private final ApiExceptionHandler handler = new ApiExceptionHandler();

    @Test
    void invalidArgumentsReturnBadRequestWithReason() {
        ResponseEntity<Map<String, String>> response =
                handler.handleInvalidArgument(
                        new IllegalArgumentException("Amount is invalid"));

        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
        assertEquals("Amount is invalid",
                response.getBody().get("message"));
    }

    @Test
    void stateConflictsReturnConflictWithReason() {
        ResponseEntity<Map<String, String>> response =
                handler.handleStateConflict(
                        new IllegalStateException(
                                "Daily payment limit exceeded"));

        assertEquals(HttpStatus.CONFLICT, response.getStatusCode());
        assertEquals("Daily payment limit exceeded",
                response.getBody().get("message"));
    }
}
