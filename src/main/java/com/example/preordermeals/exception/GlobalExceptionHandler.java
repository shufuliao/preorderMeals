package com.example.preordermeals.exception;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.server.ResponseStatusException;

import java.util.HashMap;
import java.util.Map;

@RestControllerAdvice
public class GlobalExceptionHandler {
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity handleValidationExceptions(MethodArgumentNotValidException ex){
        Map<String, String> details = new HashMap<>();
        for(org.springframework.validation.ObjectError error : ex.getBindingResult().getAllErrors()){
            String fieldName = (error instanceof FieldError) ? ((FieldError) error).getField() : error.getObjectName();
            String errorMessage = error.getDefaultMessage() != null ? error.getDefaultMessage() : "欄位驗證失敗";
            details.put(fieldName, errorMessage);
        }

        Map<String, Object> errorBody = Map.of(
                "code", "VALIDATION_FAILED",
                "message", "請求參數驗證失敗",
                "details", details
        );

        return ResponseEntity.status(HttpStatus.UNPROCESSABLE_CONTENT)
                .body(Map.of("error", errorBody));
    }

    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity handleResponseStatusException(ResponseStatusException ex) {
        HttpStatus status = HttpStatus.valueOf(ex.getStatusCode().value());
        String code = status.name();
        String message = ex.getReason() != null ? ex.getReason() : status.getReasonPhrase();

        Map<String, Object> errorBody = Map.of(
                "code", code,
                "message", message,
                "details", Map.of()
        );

        return ResponseEntity.status(status).body(Map.of("error", errorBody));
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity handleIllegalArgumentException(IllegalArgumentException ex){
        String message = ex.getMessage();
        String code = "INVALID_REQUEST";

        if(message != null) {
            if (message.contains("庫存") || message.contains("數量錯誤")) {
                code = "INSUFFICIENT_STOCK";
            } else if (message.contains("結單時間") || message.contains("過期")) {
                code = "ORDER_DEADLINE_PASSED";
            } else if (message.contains("找不到") || message.contains("not found")) {
                code = "NOT_FOUND";
            } else if (message.contains("狀態") || message.contains("不合法")) {
                code = "INVALID_STATE_TRANSITION";
            } else if (message.contains("限購")) {
                code = "PURCHASE_LIMIT_EXCEEDED";
            }
        }

        Map<String, Object> errorBody = Map.of(
                "code" , code,
                "message", message != null ? message : "請求發生錯誤",
                "details", Map.of()
        );

        HttpStatus status = HttpStatus.BAD_REQUEST;
        if("NOT_FOUND".equals(code)){
            status = HttpStatus.NOT_FOUND;
        }
        else if("INSUFFICIENT_STOCK".equals(code) || "PURCHASE_LIMIT_EXCEEDED".equals(code) || "INVALID_STATE_TRANSITION".equals(code)){
            status = HttpStatus.CONFLICT;
        }

        return ResponseEntity.status(status).body(Map.of("error", errorBody));
    }

    @ExceptionHandler(IllegalStateException.class)
    public ResponseEntity handleIllegalStateException(IllegalStateException ex){
        String message = ex.getMessage() != null ? ex.getMessage() : "狀態衝突";
        boolean isForbidden = message.contains("無權") || message.contains("權限");

        HttpStatus status = isForbidden ? HttpStatus.FORBIDDEN : HttpStatus.CONFLICT;
        String code = isForbidden ? "FORBIDDEN" : "INVALID_STATE_TRANSITION";

        Map<String, Object> errorBody = Map.of(
                "code", code,
                "message", message,
                "details", Map.of()
        );

        return ResponseEntity.status(status).body(Map.of("error", errorBody));
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity handleAllExceptions(Exception e){
        String detail = (e.getMessage() != null && !e.getMessage().isBlank()) ? e.getMessage() : e.getClass().getSimpleName();
        Map<String, Object> errorBody = Map.of(
                "code", "INTERNAL_SERVER_ERROR",
                "message", "伺服器內部錯誤: " + detail,
                "details", Map.of()
        );

        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(Map.of("error", errorBody));
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity handleNotReadableException(HttpMessageNotReadableException ex){
        Map<String, Object> errorBody = Map.of(
            "code", "INVALID_REQUEST_BODY",
            "message", "請求內容格式錯誤或無法解析",
            "details", Map.of()
        );
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(Map.of("error", errorBody));
    }

    @ExceptionHandler(MissingServletRequestParameterException.class)
    public ResponseEntity handleMissingParamException(MissingServletRequestParameterException ex){
        Map<String, Object> errorBody = Map.of(
                "code", "MISSING_PARAMETER",
                "message", "缺少必要參數: " + ex.getParameterName(),
                "details", Map.of()
        );
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(Map.of("error", errorBody));
    }

    @ExceptionHandler(BusinessException.class)
    public ResponseEntity handleBusinessException(BusinessException ex){
        Map<String, Object> errorBody = Map.of(
                "code", ex.getCode(),
                "message", ex.getMessage() != null ? ex.getMessage() : "業務處理錯誤",
                "details", Map.of()
        );
        return  ResponseEntity.status(ex.getStatus()).body(Map.of("error", errorBody));
    }
}