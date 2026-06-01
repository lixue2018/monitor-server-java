package com.monitorx.server.controller;

import com.monitorx.server.dto.ApiResponse;
import com.monitorx.server.service.DashboardService;
import com.monitorx.server.service.ReportService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * 监控数据 REST API（路径前缀 {@code /api}）。
 * 提供上报列表/详情/删除、概览、看板、项目、统计与趋势等接口，供前端控制台调用。
 */
@RestController
@RequestMapping("/api")
public class ApiController {

    private final ReportService reportService;
    private final DashboardService dashboardService;

    public ApiController(ReportService reportService, DashboardService dashboardService) {
        this.reportService = reportService;
        this.dashboardService = dashboardService;
    }

    /**
     * 分页查询上报记录。
     * 支持按 type/types、category、apikey、keyword、slowLevel、时间范围筛选。
     */
    @GetMapping("/list")
    public ApiResponse<Map<String, Object>> list(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) String type,
            @RequestParam(required = false) String types,
            @RequestParam(required = false) String category,
            @RequestParam(required = false) String apikey,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String slowLevel,
            @RequestParam(required = false) Long startTime,
            @RequestParam(required = false) Long endTime) {
        return ApiResponse.ok(reportService.list(page, size, types, type, category, apikey, keyword, slowLevel, startTime, endTime));
    }

    /** 按主键查询单条上报详情；不存在时返回 404 */
    @GetMapping("/detail/{id}")
    public ResponseEntity<ApiResponse<Map<String, Object>>> detail(@PathVariable Long id) {
        Optional<Map<String, Object>> detail = reportService.getDetail(id);
        if (detail.isPresent()) {
            return ResponseEntity.ok(ApiResponse.ok(detail.get()));
        }
        return ResponseEntity.status(HttpStatus.NOT_FOUND)
                .body(ApiResponse.<Map<String, Object>>fail("未找到"));
    }

    /** 按主键删除单条上报 */
    @DeleteMapping("/detail/{id}")
    public ApiResponse<Void> delete(@PathVariable Long id) {
        reportService.delete(id);
        return ApiResponse.ok(null, "deleted");
    }

    /**
     * 批量删除上报。
     * 请求体需包含 {@code ids} 字符串数组；为空时返回 400。
     */
    @PostMapping("/batch-delete")
    public ResponseEntity<ApiResponse<Void>> batchDelete(@RequestBody Map<String, List<String>> body) {
        List<String> ids = body.get("ids");
        if (ids == null || ids.isEmpty()) {
            return ResponseEntity.badRequest().body(ApiResponse.<Void>fail("ids 不能为空"));
        }
        reportService.batchDelete(ids);
        return ResponseEntity.ok(ApiResponse.ok(null, "deleted"));
    }

    /** 全站或单项目概览计数（总量、今日、各类错误/性能/慢接口、项目数） */
    @GetMapping("/overview")
    public ApiResponse<Map<String, Object>> overview(@RequestParam(required = false) String apikey) {
        return ApiResponse.ok(dashboardService.overview(apikey));
    }

    /** N 日内看板聚合数据（类型分布、错误趋势、性能、慢接口 Top 等） */
    @GetMapping("/dashboard")
    public ApiResponse<Map<String, Object>> dashboard(
            @RequestParam(required = false) String apikey,
            @RequestParam(defaultValue = "7") int days) {
        return ApiResponse.ok(dashboardService.dashboard(apikey, days));
    }

    /** 项目列表（优先 monitor_project 表，无数据时从上报表按 apikey 聚合） */
    @GetMapping("/projects")
    public ApiResponse<List<Map<String, Object>>> projects() {
        return ApiResponse.ok(dashboardService.projects());
    }

    /** 按 category/type 分组统计，与 Node {@code GET /api/stats} 一致 */
    @GetMapping("/stats")
    public ApiResponse<Map<String, Object>> stats(
            @RequestParam(required = false) String apikey,
            @RequestParam(defaultValue = "7") int days) {
        return ApiResponse.ok(dashboardService.stats(apikey, days));
    }

    /** 按日趋势统计（排除 performance），与 Node {@code GET /api/trend} 一致 */
    @GetMapping("/trend")
    public ApiResponse<List<Map<String, Object>>> trend(
            @RequestParam(required = false) String apikey,
            @RequestParam(defaultValue = "7") int days) {
        return ApiResponse.ok(dashboardService.trend(apikey, days));
    }
}
