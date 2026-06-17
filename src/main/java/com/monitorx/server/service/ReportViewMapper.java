package com.monitorx.server.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.monitorx.server.entity.MonitorReport;
import com.monitorx.server.util.JsonUtil;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 上报实体 → 前端视图 Map 的转换器。
 * 输出结构与 Mongo 版一致（含 {@code _id}、嵌套 {@code data}、解析后的 ext/breadcrumbs）。
 */
public final class ReportViewMapper {

    private ReportViewMapper() {
    }

    /**
     * 将 {@link MonitorReport} 转为控制台/API 使用的 Map。
     * JSON 列（ext、breadcrumbs、data）反序列化后嵌入结果。
     */
    public static Map<String, Object> toView(MonitorReport r) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("_id", String.valueOf(r.getId()));
        m.put("apikey", r.getApikey());
        m.put("type", r.getType());
        m.put("category", r.getCategory());
        m.put("status", r.getStatus());
        m.put("message", r.getMessage());
        m.put("stack", r.getStack());
        m.put("fileName", r.getFileName());
        m.put("line", r.getLineNum());
        m.put("column", r.getColumnNum());
        m.put("url", r.getUrl());
        m.put("userAgent", r.getUserAgent());
        m.put("userId", r.getUserId());
        m.put("pageUrl", r.getPageUrl());
        m.put("recordScreenId", r.getRecordScreenId());
        m.put("errorUid", r.getErrorUid());
        if (r.getExtJson() != null) {
            m.put("ext", JsonUtil.toMap(JsonUtil.readTree(r.getExtJson())));
        }
        if (r.getBreadcrumbsJson() != null) {
            m.put("breadcrumbs", JsonUtil.toMap(JsonUtil.readTree(r.getBreadcrumbsJson())));
        }
        m.put("timestamp", r.getTs());
        JsonNode data = JsonUtil.readTree(r.getDataJson());
        m.put("data", JsonUtil.toMap(data));
        if ("recordScreen".equals(r.getType()) && data.has("events") && data.get("events").isTextual()) {
            m.put("events", data.get("events").asText());
        }
        if (r.getCreatedAt() != null) {
            m.put("createdAt", r.getCreatedAt().toString());
        }
        return m;
    }
}
