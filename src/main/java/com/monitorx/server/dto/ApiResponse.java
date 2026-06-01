package com.monitorx.server.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 统一 REST API 响应包装。
 * 字段：{@code code}（0 成功 / 1 业务失败 / web-see 上报 200）、{@code msg}、{@code data}。
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class ApiResponse<T> {
    private int code;
    private String msg;
    private T data;

    /** 成功响应，code=0，msg=ok */
    public static <T> ApiResponse<T> ok(T data) {
        return new ApiResponse<>(0, "ok", data);
    }

    /** 成功响应，可自定义 msg */
    public static <T> ApiResponse<T> ok(T data, String msg) {
        return new ApiResponse<>(0, msg, data);
    }

    /** web-see /reportData 成功格式：code=200，固定中文提示 */
    public static ApiResponse<Void> webSeeOk() {
        return new ApiResponse<>(200, "上报成功！", null);
    }

    /** 失败响应，code=1 */
    public static <T> ApiResponse<T> fail(String msg) {
        return new ApiResponse<>(1, msg, null);
    }
}
