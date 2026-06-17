package com.monitorx.server.service;

import com.monitorx.server.constant.MonitorTypes;
import com.monitorx.server.entity.MonitorReport;
import com.monitorx.server.util.JsonUtil;
import com.monitorx.server.util.SlowApiLevelUtil;
import org.springframework.stereotype.Service;

import java.util.Map;

/**
 * 上报数据规范化服务。
 * 将 SDK 提交的原始 Map（含嵌套 data）转换为 {@link MonitorReport} 实体字段，并处理慢接口等级等特殊逻辑。
 */
@Service
public class ReportNormalizeService {

    private static final int MAX_MESSAGE_LEN = 8000;
    /** 兼容旧库 stack 为 VARCHAR(255)；完整 stack 见 data_json */
    private static final int MAX_STACK_LEN = 240;

    /**
     * 将单条原始上报 Map 规范化为可持久化的实体。
     * 字段取值优先级：顶层 item → data 子对象；api_slow 类型会推导 slowLevel 与展示文案。
     */
    public MonitorReport normalize(Map<String, Object> raw) {
        Map<String, Object> item = raw != null ? raw : Map.of();
        Object dataObj = item.getOrDefault("data", item);
        @SuppressWarnings("unchecked")
        Map<String, Object> data = dataObj instanceof Map<?, ?> m ? (Map<String, Object>) m : item;

        String type = str(item.get("type"), str(data.get("type"), "error"));
        String status = str(item.get("status"), str(data.get("status"), ""));
        String category = coalesce(status, item.get("category"), data.get("category"), data.get("name"));
        if (category.isEmpty()) {
            if ("performance".equals(type)) {
                category = "performance";
            } else if ("whiteScreen".equals(type)) {
                category = "whiteScreen";
            } else if ("resource_error".equals(type)) {
                category = coalesce("unknown", item.get("resourceType"), data.get("resourceType"));
            } else {
                category = "unknown";
            }
        }

        String message = coalesce("", item.get("message"), data.get("message"), data.get("errMessage"));
        if (message.isEmpty() && "resource_error".equals(type)) {
            message = coalesce("", item.get("errorMessage"), data.get("errorMessage"));
        }

        if (message.isEmpty() && isApiErrorType(type)) {
            String method = str(item.get("method"), str(data.get("method"), "GET")).toUpperCase();
            String apiUrl = coalesce("", item.get("url"), data.get("url"));
            if (!apiUrl.isEmpty()) {
                message = method + " " + apiUrl + (status.isEmpty() ? "" : " — HTTP " + status);
            }
        }

        // api_slow：根据 duration 解析慢等级，并同步到 status/category/message
        if (MonitorTypes.API_SLOW.equals(type)) {
            Long duration = num(data.get("duration"));
            String slowLevel = coalesce("", data.get("slowLevel"), SlowApiLevelUtil.resolve(duration));
            String slowLabel = str(data.get("slowLevelLabel"),
                    slowLevel != null ? SlowApiLevelUtil.LABELS.get(slowLevel) : "");
            if (slowLevel != null && !slowLevel.isEmpty()) {
                status = slowLevel;
                category = slowLevel;
            }
            if (message.isEmpty() && duration != null) {
                message = slowLabel.isEmpty()
                        ? "接口响应 " + duration + "ms"
                        : slowLabel + "：耗时 " + duration + "ms";
            }
        }

        MonitorReport r = new MonitorReport();
        r.setApikey(str(item.get("apikey"), str(item.get("app_key"), str(data.get("apikey"), str(data.get("app_key"), "")))));
        r.setType(type);
        r.setCategory(category);
        r.setStatus(status);
        r.setMessage(truncate(message, MAX_MESSAGE_LEN));
        r.setStack(truncate(str(item.get("stack"), str(data.get("stack"), str(data.get("errStack"), ""))), MAX_STACK_LEN));
        r.setFileName(str(item.get("fileName"), str(data.get("fileName"), str(data.get("filename"), ""))));
        r.setLineNum(firstInt(item.get("line"), data.get("line"), data.get("lineno")));
        r.setColumnNum(firstInt(item.get("column"), data.get("column"), data.get("colno")));
        String url = str(item.get("url"), str(data.get("url"), str(data.get("pageUrl"), "")));
        if (url.isEmpty() && "resource_error".equals(type)) {
            url = coalesce("", item.get("resourceUrl"), data.get("resourceUrl"));
        }
        r.setUrl(url);
        r.setUserAgent(str(item.get("userAgent"), str(data.get("userAgent"), "")));
        r.setUserId(coalesce("",
                item.get("userId"), item.get("user_id"),
                data.get("userId"), data.get("user_id")));
        r.setPageUrl(str(item.get("pageUrl"), str(data.get("pageUrl"), "")));
        r.setRecordScreenId(str(item.get("recordScreenId"), str(data.get("recordScreenId"), "")));
        r.setErrorUid(str(item.get("errorUid"), str(data.get("errorUid"), str(data.get("uuid"), ""))));

        Object ext = item.getOrDefault("ext", data.get("ext"));
        Object breadcrumbs = item.getOrDefault("breadcrumb", item.getOrDefault("breadcrumbs",
                data.getOrDefault("breadcrumb", data.get("breadcrumbs"))));

        r.setExtJson(ext != null ? JsonUtil.writeString(ext) : null);
        r.setBreadcrumbsJson(breadcrumbs != null ? JsonUtil.writeString(breadcrumbs) : null);
        r.setDataJson(JsonUtil.writeString(item));
        r.setTs(num(item.get("time"), num(item.get("timestamp"), num(data.get("time"), num(data.get("timestamp"), System.currentTimeMillis())))));
        return r;
    }

    private static boolean isApiErrorType(String type) {
        return MonitorTypes.API_ERROR.equals(type)
                || "xhr".equals(type)
                || "fetch".equals(type);
    }

    /** 取字符串值，空串时返回默认值 */
    private static String str(Object v, String def) {
        if (v == null) return def;
        String s = String.valueOf(v);
        return s.isEmpty() ? def : s;
    }

    /** 从左到右尝试解析为 Long，均失败返回 null */
    private static Long num(Object... vals) {
        for (Object v : vals) {
            if (v == null) continue;
            if (v instanceof Number n) return n.longValue();
            try {
                return Long.parseLong(String.valueOf(v));
            } catch (NumberFormatException ignored) {
            }
        }
        return null;
    }

    /** 取第一个能解析为整数的候选值 */
    private static Integer firstInt(Object... vals) {
        for (Object v : vals) {
            Long n = num(v);
            if (n != null) {
                return n.intValue();
            }
        }
        return null;
    }

    /** 从左到右取第一个非空非空串，否则返回 defaultValue */
    private static String coalesce(String defaultValue, Object... candidates) {
        for (Object c : candidates) {
            if (c == null) {
                continue;
            }
            String s = String.valueOf(c);
            if (!s.isEmpty()) {
                return s;
            }
        }
        return defaultValue != null ? defaultValue : "";
    }

    private static String truncate(String value, int maxLen) {
        if (value == null || value.isEmpty()) {
            return "";
        }
        if (value.length() <= maxLen) {
            return value;
        }
        final String suffix = "...[truncated]";
        int keep = Math.max(1, maxLen - suffix.length());
        return value.substring(0, keep) + suffix;
    }
}
