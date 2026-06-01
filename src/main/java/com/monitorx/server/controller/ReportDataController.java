package com.monitorx.server.controller;

import com.monitorx.server.dto.ApiResponse;
import com.monitorx.server.service.ReportService;
import com.monitorx.server.util.ReportPayloadParser;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.*;

import java.io.IOException;
import java.util.List;
import java.util.Map;

/**
 * 前端监控 SDK 上报接收入口。
 * 支持 web-see 原始请求体（{@code /reportData}）与标准 JSON API（{@code /api/report}）。
 */
@RestController
public class ReportDataController {

    private final ReportService reportService;
    private final ReportPayloadParser payloadParser;

    public ReportDataController(ReportService reportService, ReportPayloadParser payloadParser) {
        this.reportService = reportService;
        this.payloadParser = payloadParser;
    }

    /**
     * web-see 上报入口：从 HttpServletRequest 读取原始 body 并解析。
     * 解析成功后批量入库；响应使用 web-see 约定的 code=200 格式。
     */
    @PostMapping("/reportData")
    public ApiResponse<Void> reportData(HttpServletRequest request) throws Exception {
        Object parsed = payloadParser.parseRequest(request);
        List<Map<String, Object>> list = payloadParser.toReportList(parsed);
        if (!list.isEmpty()) {
            reportService.saveReports(list);
        }
        return ApiResponse.webSeeOk();
    }

    /**
     * 标准 JSON 上报入口：body 可为对象、数组或 JSON 字符串。
     * 空列表不入库；成功返回 {@code ApiResponse.ok}。
     */
    @PostMapping("/api/report")
    public ApiResponse<Void> apiReport(@RequestBody(required = false) Object body) throws IOException {
        Object parsed = payloadParser.parseBody(body);
        List<Map<String, Object>> list = payloadParser.toReportList(parsed);
        if (!list.isEmpty()) {
            reportService.saveReports(list);
        }
        return ApiResponse.ok(null);
    }
}
