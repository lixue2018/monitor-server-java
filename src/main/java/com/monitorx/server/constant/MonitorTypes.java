package com.monitorx.server.constant;

import java.util.List;
import java.util.Set;

/**
 * 监控上报类型常量与分组列表。
 * 用于看板统计、侧边栏错误分类及 SQL IN 条件拼装。
 */
public final class MonitorTypes {

    public static final String JS_ERROR = "js_error";
    public static final String API_ERROR = "api_error";
    public static final String API_SLOW = "api_slow";
    public static final String PERFORMANCE = "performance";

    /** 侧边栏展示用的错误相关 type 列表 */
    public static final List<String> SIDEBAR_ERROR_TYPES = List.of(
            JS_ERROR, "error", "promise_error", "unhandledrejection", "vue_error",
            "resource_error", "resource", API_ERROR, "xhr", "fetch",
            "custom_event", "custom", "page_view", "whiteScreen", "recordScreen"
    );

    /** 接口错误类 type（含 xhr/fetch） */
    public static final List<String> API_ERROR_TYPES = List.of(API_ERROR, "xhr", "fetch");
    public static final List<String> API_SLOW_TYPES = List.of(API_SLOW);

    /**
     * 「错误类」统计集合：侧边栏类型中排除 API 错误与慢接口。
     * 用于 errorCount、errorTrend 等聚合。
     */
    public static final Set<String> ERROR_CLASS_TYPES = SIDEBAR_ERROR_TYPES.stream()
            .filter(t -> !API_ERROR_TYPES.contains(t) && !API_SLOW_TYPES.contains(t))
            .collect(java.util.stream.Collectors.toUnmodifiableSet());

    private MonitorTypes() {
    }
}
