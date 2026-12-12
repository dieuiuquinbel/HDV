package com.sportbooking.notificationservice.ngoaile;

import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.Map;

@RestControllerAdvice
@Slf4j
public class XuLyLoiHeThong {

    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<Map<String, Object>> xuLyTrangThai(ResponseStatusException ex, HttpServletRequest request) {
        int status = ex.getStatusCode().value();
        return ResponseEntity.status(ex.getStatusCode()).body(Map.of(
                "timestamp", Instant.now().toString(),
                "status", status,
                "code", "NOTIFICATION_ERROR",
                "message", ex.getReason() != null ? ex.getReason() : "Yêu cầu không hợp lệ",
                "path", request.getRequestURI()
        ));
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<Map<String, Object>> xuLyLoiChung(Exception ex, HttpServletRequest request) {
        log.error("Loi he thong khong mong doi tai {}: {}", request.getRequestURI(), ex.getMessage(), ex);
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(Map.of(
                "timestamp", Instant.now().toString(),
                "status", 500,
                "code", "INTERNAL_SERVER_ERROR",
                "message", "Đã xảy ra lỗi hệ thống. Vui lòng thử lại sau.",
                "path", request.getRequestURI()
        ));
    }
}
