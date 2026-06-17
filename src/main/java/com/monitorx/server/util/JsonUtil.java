package com.monitorx.server.util;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;

/**
 * Jackson JSON 工具类（静态方法）。
 * 提供读写 JSON 树、序列化字符串及 Object ↔ Map 转换；解析失败时返回空对象避免中断业务。
 */
public final class JsonUtil {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private JsonUtil() {
    }

    /** 获取共享 ObjectMapper 实例 */
    public static ObjectMapper mapper() {
        return MAPPER;
    }

    /** 解析 JSON 字符串为 JsonNode；失败时返回空 ObjectNode */
    public static JsonNode readTree(String json) {
        try {
            return MAPPER.readTree(json);
        } catch (Exception e) {
            return MAPPER.createObjectNode();
        }
    }

  /** 将对象序列化为 JSON 字符串；失败时返回 "{}" 并打日志 */
  public static String writeString(Object obj) {
    try {
      return MAPPER.writeValueAsString(obj);
    } catch (Exception e) {
      System.err.println("[MonitorX] data_json 序列化失败: " + e.getMessage());
      return "{}";
    }
  }

    /** 创建空 ObjectNode */
    public static ObjectNode objectNode() {
        return MAPPER.createObjectNode();
    }

    /** 将任意对象转为 {@code Map<String, Object>}；null 返回空 Map */
    @SuppressWarnings("unchecked")
    public static java.util.Map<String, Object> toMap(Object obj) {
        if (obj == null) return java.util.Map.of();
        return MAPPER.convertValue(obj, new TypeReference<>() {
        });
    }
}
