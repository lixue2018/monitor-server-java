package com.monitorx.server.controller;

import com.monitorx.server.dto.ApiResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 服务发现与健康检查接口。
 * 根路径返回常用 endpoint 列表；{@code /health} 探测 MySQL 连通性。
 */
@RestController
public class HealthController {

    private final JdbcTemplate jdbc;

    @Value("${spring.datasource.url}")
    private String datasourceUrl;

    public HealthController(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** 服务元信息与主要 API 路径，便于运维或 SDK 探测 */
    @GetMapping("/")
    public Map<String, Object> root() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("service", "monitor-server-java");
        m.put("endpoints", List.of("/health", "/reportData", "/api/dashboard", "/api/overview", "/api/list"));
        return m;
    }

    /**
     * 健康检查：执行 {@code SELECT 1} 判断 MySQL 是否可用。
     * 数据源 URL 中账号密码段会脱敏后返回。
     */
    @GetMapping({"/health", "/api/health"})
    public ApiResponse<Map<String, Object>> health() {
        boolean mysql = false;
        try {
            jdbc.queryForObject("SELECT 1", Integer.class);
            mysql = true;
        } catch (Exception ignored) {
            // 连接失败时 mysql 保持 false
        }
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("service", "monitor-server-java");
        data.put("server", true);
        data.put("mysql", mysql);
        data.put("mongo", false);
        data.put("datasourceUrl", datasourceUrl.replaceAll("//[^@]+@", "//***@"));
        return ApiResponse.ok(data);
    }
}
