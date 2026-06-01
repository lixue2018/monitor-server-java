package com.monitorx.server.util;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

/**
 * SDK 上报请求体解析器。
 * 兼容 JSON 对象/数组、text/plain 字符串与空体，行为对齐 Node {@code parseReportBody}。
 */
@Component
public class ReportPayloadParser {

    private final ObjectMapper objectMapper;

    public ReportPayloadParser(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    /** 从 HttpServletRequest 读取原始字节并解析为 Object（Map/List/null） */
    public Object parseRequest(HttpServletRequest request) throws IOException {
        byte[] bytes = request.getInputStream().readAllBytes();
        if (bytes.length == 0) {
            return null;
        }
        return parseText(new String(bytes, StandardCharsets.UTF_8));
    }

    /**
     * 解析 Spring 已反序列化的 body：支持 String、byte[] 或已解析的 Map/List。
     */
    public Object parseBody(Object body) throws IOException {
        if (body == null) {
            return null;
        }
        if (body instanceof String s) {
            return parseText(s);
        }
        if (body instanceof byte[] bytes) {
            if (bytes.length == 0) {
                return null;
            }
            return parseText(new String(bytes, StandardCharsets.UTF_8));
        }
        return body;
    }

    /**
     * 将解析结果转为上报条目的 Map 列表。
     * 数组则每项一条；单对象则包装为长度为 1 的列表；null 返回空列表。
     */
    public List<Map<String, Object>> toReportList(Object parsed) {
        if (parsed == null) {
            return List.of();
        }
        if (parsed instanceof List<?> list) {
            return list.stream().map(JsonUtil::toMap).toList();
        }
        return List.of(JsonUtil.toMap(parsed));
    }

    /** 将 UTF-8 文本 trim 后按 JSON 解析；空串返回 null */
    private Object parseText(String text) throws IOException {
        String trimmed = text == null ? "" : text.trim();
        if (trimmed.isEmpty()) {
            return null;
        }
        return objectMapper.readValue(trimmed, Object.class);
    }
}
