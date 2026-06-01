package com.monitorx.server.config;

import com.monitorx.server.dto.ApiResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * 全局 REST 异常处理器。转成 JSON 错误响应，这也是典型 REST 服务做法。
 * 将未捕获异常转为统一的 {@link ApiResponse} JSON，避免堆栈直接暴露给客户端。
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    /**
     * 数据库访问失败：记录完整堆栈，对客户端返回 503 与简要原因。
     */
    @ExceptionHandler(DataAccessException.class)
    public ResponseEntity<ApiResponse<Void>> dbError(DataAccessException e) {
        Throwable cause = e.getMostSpecificCause();
        log.error("数据库访问失败", e);
        String hint = cause.getMessage() != null ? cause.getMessage() : e.getMessage();
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                .body(ApiResponse.<Void>fail("数据库错误: " + hint));
    }

    /**
     * 其它未分类异常：返回 500，message 优先取异常文本，否则为「服务器错误」。
     */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiResponse<Void>> other(Exception e) {
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(ApiResponse.<Void>fail(e.getMessage() != null ? e.getMessage() : "服务器错误"));
    }
}
