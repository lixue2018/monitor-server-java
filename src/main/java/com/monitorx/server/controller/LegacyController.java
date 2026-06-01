package com.monitorx.server.controller;

import com.monitorx.server.service.ReportService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * 兼容 web-see / 旧版 Node 服务的 GET 接口。
 * 响应格式为 {@code { code: 200, data: ... }}，与历史前端保持一致。
 */
@RestController
public class LegacyController {

    private final ReportService reportService;

    public LegacyController(ReportService reportService) {
        this.reportService = reportService;
    }

    /**
     * 错误类上报列表（排除 performance、recordScreen）。
     * 最多返回 500 条，按时间倒序。
     */
    @GetMapping("/getErrorList")
    public Map<String, Object> getErrorList(@RequestParam(required = false) String apikey) {
        List<Map<String, Object>> list = reportService.getErrorList(apikey);
        return Map.of("code", 200, "data", list);
    }

    /** 按录屏 ID 查询关联上报（列字段或 data_json 内 recordScreenId 匹配） */
    @GetMapping("/getRecordScreenId")
    public Map<String, Object> getRecordScreenId(@RequestParam String id) {
        List<Map<String, Object>> list = reportService.getRecordScreen(id);
        return Map.of("code", 200, "data", list);
    }
}
