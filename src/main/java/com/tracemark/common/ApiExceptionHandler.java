package com.tracemark.common;

import java.time.Instant;
import java.util.*;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestControllerAdvice
public class ApiExceptionHandler {
  @ExceptionHandler(ResponseStatusException.class)
  public ResponseEntity<Map<String, Object>> status(ResponseStatusException ex) {
    HttpStatusCode code = ex.getStatusCode();
    return ResponseEntity.status(code)
        .body(
            Map.of(
                "timestamp",
                Instant.now(),
                "status",
                code.value(),
                "error",
                HttpStatus.valueOf(code.value()).getReasonPhrase(),
                "message",
                ex.getReason() == null ? "Request failed" : ex.getReason()));
  }

  @ExceptionHandler(Exception.class)
  public ResponseEntity<Map<String, Object>> unexpected(Exception ex) {
    return ResponseEntity.status(500)
        .body(
            Map.of(
                "timestamp",
                Instant.now(),
                "status",
                500,
                "error",
                "Internal Server Error",
                "message",
                "Request could not be completed"));
  }
}
