package com.monitorx.server.service;

import com.monitorx.server.constant.MonitorTypes;
import com.monitorx.server.entity.MonitorProject;
import com.monitorx.server.repository.MonitorProjectRepository;
import com.monitorx.server.repository.MonitorReportRepository;
import com.monitorx.server.util.SlowApiLevelUtil;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 看板与统计聚合服务。
 * 大量使用原生 SQL（JdbcTemplate）做分组、趋势与 Top N 查询；行为与 Node 版 dashboard/stats/trend 对齐。
 */
@Service
public class DashboardService {

    private final JdbcTemplate jdbc;
    private final MonitorReportRepository reportRepository;
    private final MonitorProjectRepository projectRepository;

    public DashboardService(JdbcTemplate jdbc,
                            MonitorReportRepository reportRepository,
                            MonitorProjectRepository projectRepository) {
        this.jdbc = jdbc;
        this.reportRepository = reportRepository;
        this.projectRepository = projectRepository;
    }

    /** 全站或单项目概览：总量、今日、错误/性能/慢接口计数、项目数 */
    public Map<String, Object> overview(String apikey) {
        long todayTs = LocalDate.now(ZoneId.systemDefault()).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli();
        String akFilter = apikeyClause(apikey);
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("total", count("SELECT COUNT(*) FROM monitor_report WHERE 1=1" + akFilter, apikeyParams(apikey)));
        m.put("todayCount", count("SELECT COUNT(*) FROM monitor_report WHERE ts >= ?" + akFilter, withApikey(todayTs, apikey)));
        m.put("errorCount", countTypes(MonitorTypes.ERROR_CLASS_TYPES.stream().toList(), apikey));
        m.put("performanceCount", count("SELECT COUNT(*) FROM monitor_report WHERE type = 'performance'" + akFilter, apikeyParams(apikey)));
        m.put("apiErrorCount", countTypes(MonitorTypes.API_ERROR_TYPES, apikey));
        m.put("apiSlowCount", countTypes(MonitorTypes.API_SLOW_TYPES, apikey));
        if (apikey != null && !apikey.isBlank() && !"all".equals(apikey)) {
            m.put("projectCount", 1);
        } else {
            m.put("projectCount", reportRepository.countDistinctApikey());
        }
        return m;
    }

    /**
     * 看板主接口：在指定天数内聚合类型分布、错误趋势、性能摘要、
     * API 状态、慢接口分布与 Top 页面/消息/慢接口等。
     */
    public Map<String, Object> dashboard(String apikey, int days) {
        long since = sinceDaysStart(days);
        long todayTs = LocalDate.now(ZoneId.systemDefault()).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli();
        String ak = apikeyClause(apikey);
        Object[] akParams = apikeyParams(apikey);

        List<Map<String, Object>> typeRows = jdbc.queryForList(
                "SELECT type AS t, COUNT(*) AS c FROM monitor_report WHERE ts >= ?" + ak + " GROUP BY type ORDER BY c DESC",
                mergeParams(since, akParams));

        Map<String, Object> summary = buildSummary(typeRows, since, todayTs, apikey);

        List<Map<String, Object>> errorTrend = jdbc.queryForList(
                "SELECT DATE(FROM_UNIXTIME(ts/1000)) AS d, COUNT(*) AS c FROM monitor_report WHERE ts >= ?"
                        + ak + " AND type IN (" + inClause(MonitorTypes.ERROR_CLASS_TYPES.size()) + ")"
                        + " GROUP BY 1 ORDER BY 1",
                bindSinceApikeyTypes(since, apikey, MonitorTypes.ERROR_CLASS_TYPES));

        List<Map<String, Object>> trendByType = jdbc.queryForList(
                "SELECT DATE(FROM_UNIXTIME(ts/1000)) AS d, type AS t, COUNT(*) AS c FROM monitor_report WHERE ts >= ?"
                        + ak + " AND type IN (" + inClause(MonitorTypes.ERROR_CLASS_TYPES.size()) + ")"
                        + " GROUP BY 1, 2 ORDER BY 1",
                bindSinceApikeyTypes(since, apikey, MonitorTypes.ERROR_CLASS_TYPES));

        Map<String, Object> errorTrendByType = buildTrendByType(trendByType);

        Map<String, Object> perf = perfSummary(since, apikey);
        List<Map<String, Object>> apiStatus = jdbc.queryForList(
                "SELECT COALESCE(NULLIF(status,''), JSON_UNQUOTE(JSON_EXTRACT(data_json,'$.status')), 'unknown') AS s, COUNT(*) AS c"
                        + " FROM monitor_report WHERE ts >= ?" + ak + " AND type IN ('api_error','xhr','fetch')"
                        + " GROUP BY 1 ORDER BY c DESC",
                mergeParams(since, akParams));

        Map<String, Object> slowSummary = slowSummary(since, apikey);
        List<Map<String, Object>> slowLevelRows = slowLevelDistribution(since, apikey);
        List<Map<String, Object>> topSlow = topSlowApis(since, apikey);
        List<Map<String, Object>> topPages = topPages(since, apikey);
        List<Map<String, Object>> topMessages = topMessages(since, apikey);
        List<Map<String, Object>> projectBreakdown = projectBreakdown(since, apikey);

        // 组装看板响应体，字段名与 Node dashboard API 保持一致
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("summary", summary);
        result.put("typeDistribution", typeRows.stream().map(r -> mapRow(
                "type", String.valueOf(r.get("t")),
                "count", ((Number) r.get("c")).longValue()
        )).toList());
        result.put("errorTrend", errorTrend.stream().map(r -> mapRow(
                "date", String.valueOf(r.get("d")),
                "count", ((Number) r.get("c")).longValue()
        )).toList());
        result.put("errorTrendByType", errorTrendByType);
        result.put("performanceSummary", perf);
        result.put("apiStatusDistribution", apiStatus.stream().map(r -> mapRow(
                "status", String.valueOf(r.get("s")),
                "count", ((Number) r.get("c")).longValue()
        )).toList());
        result.put("slowApiSummary", slowSummary);
        result.put("slowLevelDistribution", slowLevelRows);
        result.put("topSlowApis", topSlow);
        result.put("topPages", topPages);
        result.put("topMessages", topMessages);
        result.put("projectBreakdown", projectBreakdown);
        return result;
    }

    /** 按 category/type 分组统计，与 Node {@code GET /api/stats} 一致 */
    public Map<String, Object> stats(String apikey, int days) {
        long since = sinceDaysStart(days);
        String ak = apikeyClause(apikey);
        Object[] akParams = apikeyParams(apikey);

        List<Map<String, Object>> byCategory = jdbc.queryForList(
                "SELECT category AS _id, COUNT(*) AS count FROM monitor_report WHERE ts >= ?" + ak
                        + " GROUP BY category ORDER BY count DESC",
                mergeParams(since, akParams)
        );
        List<Map<String, Object>> byType = jdbc.queryForList(
                "SELECT type AS _id, COUNT(*) AS count FROM monitor_report WHERE ts >= ?" + ak
                        + " GROUP BY type ORDER BY count DESC",
                mergeParams(since, akParams)
        );
        long total = count("SELECT COUNT(*) FROM monitor_report WHERE ts >= ?" + ak, since, akParams);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("total", total);
        result.put("byCategory", byCategory.stream().map(this::statsRow).toList());
        result.put("byType", byType.stream().map(this::statsRow).toList());
        return result;
    }

    /** 按日计数趋势（排除 performance），与 Node {@code GET /api/trend} 一致 */
    public List<Map<String, Object>> trend(String apikey, int days) {
        long since = sinceDaysStart(days);
        String ak = apikeyClause(apikey);
        return jdbc.queryForList(
                "SELECT DATE(FROM_UNIXTIME(ts/1000)) AS _id, COUNT(*) AS count FROM monitor_report"
                        + " WHERE ts >= ?" + ak + " AND type <> 'performance'"
                        + " GROUP BY 1 ORDER BY 1",
                mergeParams(since, apikeyParams(apikey))
        ).stream().map(r -> {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("_id", String.valueOf(r.get("_id")));
            row.put("count", ((Number) r.get("count")).longValue());
            return row;
        }).toList();
    }

    /** 将 stats 查询行转为 {_id, count} 结构 */
    private Map<String, Object> statsRow(Map<String, Object> r) {
        Map<String, Object> row = new LinkedHashMap<>();
        Object id = r.get("_id");
        row.put("_id", id != null ? String.valueOf(id) : "unknown");
        row.put("count", ((Number) r.get("count")).longValue());
        return row;
    }

    /** 项目列表：优先读 monitor_project，无记录时从上报表按 apikey 聚合 */
    public List<Map<String, Object>> projects() {
        List<MonitorProject> rows = projectRepository.findAll();
        if (!rows.isEmpty()) {
            return rows.stream()
                    .sorted(Comparator.comparing(MonitorProject::getLastReportAt, Comparator.nullsLast(Comparator.reverseOrder())))
                    .map(p -> {
                        Map<String, Object> m = new LinkedHashMap<>();
                        m.put("apikey", p.getApikey());
                        m.put("name", p.getName());
                        m.put("count", p.getReportCount());
                        m.put("lastReportAt", p.getLastReportAt());
                        return m;
                    }).toList();
        }
        return jdbc.queryForList(
                "SELECT apikey AS apikey, COUNT(*) AS count FROM monitor_report WHERE apikey IS NOT NULL AND apikey <> '' GROUP BY apikey ORDER BY count DESC"
        );
    }

    /** 从类型分布行汇总 dashboard summary 各计数（含慢接口分档） */
    private Map<String, Object> buildSummary(List<Map<String, Object>> typeRows, long since, long todayTs, String apikey) {
        Map<String, Long> typeCount = typeRows.stream().collect(Collectors.toMap(
                r -> String.valueOf(r.get("t")),
                r -> ((Number) r.get("c")).longValue(),
                Long::sum
        ));
        long errorCount = typeCount.entrySet().stream()
                .filter(e -> MonitorTypes.ERROR_CLASS_TYPES.contains(e.getKey()))
                .mapToLong(Map.Entry::getValue).sum();
        long apiError = countApiErrors(since, apikey);
        long apiSlow = typeCount.getOrDefault(MonitorTypes.API_SLOW, 0L);

        List<Map<String, Object>> slowLevels = slowLevelDistribution(since, apikey);
        Map<String, Long> slowMap = slowLevels.stream().collect(Collectors.toMap(
                r -> String.valueOf(r.get("level")),
                r -> ((Number) r.get("count")).longValue()
        ));

        Map<String, Object> s = new LinkedHashMap<>();
        s.put("totalInRange", typeCount.values().stream().mapToLong(Long::longValue).sum());
        s.put("todayCount", count("SELECT COUNT(*) FROM monitor_report WHERE ts >= ?" + apikeyClause(apikey), withApikey(todayTs, apikey)));
        s.put("errorCount", errorCount);
        s.put("performanceCount", typeCount.getOrDefault(MonitorTypes.PERFORMANCE, 0L));
        s.put("apiErrorCount", apiError);
        s.put("apiSlowCount", apiSlow);
        s.put("apiSlowMildCount", slowMap.getOrDefault("mild", 0L));
        s.put("apiSlowModerateCount", slowMap.getOrDefault("moderate", 0L));
        s.put("apiSlowSlowCount", slowMap.getOrDefault("slow", 0L));
        s.put("apiSlowCriticalCount", slowMap.getOrDefault("critical", 0L));
        s.put("performanceSamples", typeCount.getOrDefault(MonitorTypes.PERFORMANCE, 0L));
        return s;
    }

    /** 将「日期 × 类型」SQL 结果转为 { dates, series[{ type, data }] } 折线图结构 */
    private Map<String, Object> buildTrendByType(List<Map<String, Object>> rows) {
        Set<String> dates = new TreeSet<>();
        Set<String> types = new LinkedHashSet<>();
        Map<String, Map<String, Long>> matrix = new HashMap<>();
        for (Map<String, Object> r : rows) {
            String day = String.valueOf(r.get("d"));
            String type = String.valueOf(r.get("t"));
            long c = ((Number) r.get("c")).longValue();
            dates.add(day);
            types.add(type);
            matrix.computeIfAbsent(type, k -> new HashMap<>()).put(day, c);
        }
        List<String> dateList = new ArrayList<>(dates);
        List<Map<String, Object>> series = types.stream().map(type -> {
            Map<String, Long> byDay = matrix.getOrDefault(type, Map.of());
            List<Long> data = dateList.stream().map(d -> byDay.getOrDefault(d, 0L)).toList();
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("type", type);
            item.put("data", data);
            return item;
        }).toList();
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("dates", dateList);
        out.put("series", series);
        return out;
    }

    /** 性能类上报的样本数与 Web Vitals 等指标均值 */
    private Map<String, Object> perfSummary(long since, String apikey) {
        String ak = apikeyClause(apikey);
        List<Map<String, Object>> rows = jdbc.queryForList(
                "SELECT COUNT(*) AS cnt,"
                        + " AVG(CAST(JSON_EXTRACT(data_json,'$.fp') AS DECIMAL(20,4))) AS avgFp,"
                        + " AVG(CAST(JSON_EXTRACT(data_json,'$.fcp') AS DECIMAL(20,4))) AS avgFcp,"
                        + " AVG(CAST(JSON_EXTRACT(data_json,'$.lcp') AS DECIMAL(20,4))) AS avgLcp,"
                        + " AVG(CAST(JSON_EXTRACT(data_json,'$.fid') AS DECIMAL(20,4))) AS avgFid,"
                        + " AVG(CAST(JSON_EXTRACT(data_json,'$.cls') AS DECIMAL(20,4))) AS avgCls,"
                        + " AVG(CAST(JSON_EXTRACT(data_json,'$.ttfb') AS DECIMAL(20,4))) AS avgTtfb,"
                        + " AVG(CAST(JSON_EXTRACT(data_json,'$.domReady') AS DECIMAL(20,4))) AS avgDomReady,"
                        + " AVG(CAST(JSON_EXTRACT(data_json,'$.loadTime') AS DECIMAL(20,4))) AS avgLoadTime"
                        + " FROM monitor_report WHERE ts >= ? AND type = 'performance'" + ak,
                mergeParams(since, apikeyParams(apikey)));
        Map<String, Object> r = rows.isEmpty() ? Map.of() : rows.get(0);
        Map<String, Object> p = new LinkedHashMap<>();
        p.put("count", num(r.get("cnt")));
        p.put("avgFp", round(r.get("avgFp"), 0));
        p.put("avgFcp", round(r.get("avgFcp"), 0));
        p.put("avgLcp", round(r.get("avgLcp"), 0));
        p.put("avgFid", round(r.get("avgFid"), 0));
        p.put("avgCls", round(r.get("avgCls"), 4));
        p.put("avgTtfb", round(r.get("avgTtfb"), 0));
        p.put("avgDomReady", round(r.get("avgDomReady"), 0));
        p.put("avgLoadTime", round(r.get("avgLoadTime"), 0));
        return p;
    }

    /** 慢接口上报的数量、平均与最大耗时 */
    private Map<String, Object> slowSummary(long since, String apikey) {
        String ak = apikeyClause(apikey);
        List<Map<String, Object>> rows = jdbc.queryForList(
                "SELECT COUNT(*) AS cnt,"
                        + " AVG(CAST(JSON_EXTRACT(data_json,'$.duration') AS DECIMAL(20,4))) AS avgDur,"
                        + " MAX(CAST(JSON_EXTRACT(data_json,'$.duration') AS UNSIGNED)) AS maxDur"
                        + " FROM monitor_report WHERE ts >= ? AND type = 'api_slow'" + ak,
                mergeParams(since, apikeyParams(apikey)));
        Map<String, Object> r = rows.isEmpty() ? Map.of() : rows.get(0);
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("count", num(r.get("cnt")));
        m.put("avgDuration", round(r.get("avgDur"), 0));
        m.put("maxDuration", round(r.get("maxDur"), 0));
        return m;
    }

    /** 慢接口按 mild/moderate/slow/critical 分档的数量分布 */
    private List<Map<String, Object>> slowLevelDistribution(long since, String apikey) {
        String ak = apikeyClause(apikey);
        List<Map<String, Object>> rows = jdbc.queryForList(
                "SELECT COALESCE(NULLIF(status,''),"
                        + " CASE"
                        + " WHEN CAST(JSON_EXTRACT(data_json,'$.duration') AS UNSIGNED) < 3000 THEN 'mild'"
                        + " WHEN CAST(JSON_EXTRACT(data_json,'$.duration') AS UNSIGNED) < 5000 THEN 'moderate'"
                        + " WHEN CAST(JSON_EXTRACT(data_json,'$.duration') AS UNSIGNED) <= 10000 THEN 'slow'"
                        + " ELSE 'critical' END) AS lv, COUNT(*) AS c"
                        + " FROM monitor_report WHERE ts >= ? AND type = 'api_slow'" + ak
                        + " GROUP BY 1 ORDER BY c DESC",
                mergeParams(since, apikeyParams(apikey)));
        return rows.stream().map(r -> {
            String level = String.valueOf(r.get("lv"));
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("level", level);
            m.put("label", SlowApiLevelUtil.LABELS.getOrDefault(level, level));
            m.put("count", ((Number) r.get("c")).longValue());
            return m;
        }).toList();
    }

    /** 慢接口 Top 10 URL（按出现次数） */
    private List<Map<String, Object>> topSlowApis(long since, String apikey) {
        String ak = apikeyClause(apikey);
        return jdbc.queryForList(
                "SELECT u, c, avgDur FROM ("
                        + " SELECT COALESCE(NULLIF(url,''), JSON_UNQUOTE(JSON_EXTRACT(data_json,'$.url'))) AS u,"
                        + " COUNT(*) AS c, AVG(CAST(JSON_EXTRACT(data_json,'$.duration') AS DECIMAL(20,4))) AS avgDur"
                        + " FROM monitor_report WHERE ts >= ? AND type = 'api_slow'" + ak
                        + " GROUP BY 1) t WHERE u IS NOT NULL AND u <> '' ORDER BY c DESC LIMIT 10",
                mergeParams(since, apikeyParams(apikey))
        ).stream().map(r -> mapRow(
                "url", String.valueOf(r.get("u")),
                "count", ((Number) r.get("c")).longValue(),
                "avgDuration", round(r.get("avgDur"), 0)
        )).toList();
    }

    /** 错误类上报 Top 10 页面 URL */
    private List<Map<String, Object>> topPages(long since, String apikey) {
        String ak = apikeyClause(apikey);
        return jdbc.queryForList(
                "SELECT p, c FROM ("
                        + " SELECT COALESCE(NULLIF(page_url,''), url) AS p, COUNT(*) AS c FROM monitor_report WHERE ts >= ?"
                        + ak + " AND type IN (" + inClause(MonitorTypes.ERROR_CLASS_TYPES.size()) + ")"
                        + " GROUP BY 1) t WHERE p IS NOT NULL AND p <> '' ORDER BY c DESC LIMIT 10",
                bindSinceApikeyTypes(since, apikey, MonitorTypes.ERROR_CLASS_TYPES)
        ).stream().map(r -> mapRow(
                "pageUrl", String.valueOf(r.get("p")),
                "count", ((Number) r.get("c")).longValue()
        )).toList();
    }

    /** 错误类上报 Top 10 消息文案 */
    private List<Map<String, Object>> topMessages(long since, String apikey) {
        String ak = apikeyClause(apikey);
        return jdbc.queryForList(
                "SELECT message AS m, COUNT(*) AS c, MIN(type) AS t FROM monitor_report WHERE ts >= ?"
                        + ak + " AND type IN (" + inClause(MonitorTypes.ERROR_CLASS_TYPES.size()) + ")"
                        + " AND message IS NOT NULL AND message <> '' GROUP BY 1 ORDER BY c DESC LIMIT 10",
                bindSinceApikeyTypes(since, apikey, MonitorTypes.ERROR_CLASS_TYPES)
        ).stream().map(r -> mapRow(
                "message", String.valueOf(r.get("m")),
                "count", ((Number) r.get("c")).longValue(),
                "type", String.valueOf(r.get("t"))
        )).toList();
    }

    /** 全站模式下各 apikey 上报量 Top 20；已指定 apikey 时返回空列表 */
    private List<Map<String, Object>> projectBreakdown(long since, String apikey) {
        if (apikey != null && !apikey.isBlank() && !"all".equals(apikey)) return List.of();
        return jdbc.queryForList(
                "SELECT apikey AS apikey, COUNT(*) AS count FROM monitor_report WHERE ts >= ? AND apikey IS NOT NULL AND apikey <> ''"
                        + " GROUP BY apikey ORDER BY count DESC LIMIT 20",
                since
        );
    }

    /**
     * 近 N 天统计起点：从今天往前第 N 天的 0 点（含该日全天）。
     * 避免滚动 168 小时窗口把边界日清晨的数据漏统计（如 api_error 在 7 天前凌晨）。
     */
    private static long sinceDaysStart(int days) {
        int safeDays = Math.max(1, days);
        return LocalDate.now(ZoneId.systemDefault())
                .minusDays(safeDays)
                .atStartOfDay(ZoneId.systemDefault())
                .toInstant()
                .toEpochMilli();
    }

    /** API 错误计数（含 xhr/fetch 旧版 type） */
    private long countApiErrors(long since, String apikey) {
        String ak = apikeyClause(apikey);
        return count(
                "SELECT COUNT(*) FROM monitor_report WHERE ts >= ?" + ak
                        + " AND type IN (" + inClause(MonitorTypes.API_ERROR_TYPES.size()) + ")",
                bindSinceApikeyTypes(since, apikey, MonitorTypes.API_ERROR_TYPES)
        );
    }

    /** 执行 COUNT SQL，无结果时返回 0 */
    private long count(String sql, Object... params) {
        Long v = jdbc.queryForObject(sql, Long.class, params);
        return v != null ? v : 0;
    }

    /** 带 since 与 apikey 参数的 COUNT 查询 */
    private long count(String sql, long since, Object[] akParams) {
        Object[] params = mergeParams(since, akParams);
        Long v = jdbc.queryForObject(sql, Long.class, params);
        return v != null ? v : 0;
    }

    /** 统计指定 type 列表内的上报条数 */
    private long countTypes(List<String> types, String apikey) {
        if (types.isEmpty()) return 0;
        String ak = apikeyClause(apikey);
        List<Object> params = new ArrayList<>(types);
        params.addAll(Arrays.asList(apikeyParams(apikey)));
        return count("SELECT COUNT(*) FROM monitor_report WHERE type IN (" + inClause(types.size()) + ")" + ak,
                params.toArray());
    }

    /** 将首个参数与 apikey 参数合并为 JDBC 参数数组 */
    private static Object[] withApikey(Object first, String apikey) {
        List<Object> list = new ArrayList<>();
        list.add(first);
        list.addAll(Arrays.asList(apikeyParams(apikey)));
        return list.toArray();
    }

    /** apikey 有效且非 all 时追加 {@code AND apikey = ?} */
    private static String apikeyClause(String apikey) {
        if (apikey == null || apikey.isBlank() || "all".equals(apikey)) return "";
        return " AND apikey = ?";
    }

    /** 与 apikeyClause 配套的占位符参数 */
    private static Object[] apikeyParams(String apikey) {
        if (apikey == null || apikey.isBlank() || "all".equals(apikey)) return new Object[0];
        return new Object[]{apikey};
    }

    /** 绑定 since + apikey + IN 类型列表的 JDBC 参数顺序 */
    private static Object[] bindSinceApikeyTypes(long since, String apikey, Collection<String> types) {
        List<Object> list = new ArrayList<>();
        list.add(since);
        list.addAll(Arrays.asList(apikeyParams(apikey)));
        list.addAll(types);
        return list.toArray();
    }

    /** since 与 apikey 参数合并 */
    private static Object[] mergeParams(long since, Object[] akParams) {
        List<Object> list = new ArrayList<>();
        list.add(since);
        list.addAll(Arrays.asList(akParams));
        return list.toArray();
    }

    /** 生成 n 个 {@code ?} 的 IN 子句占位 */
    private static String inClause(int n) {
        return String.join(",", Collections.nCopies(n, "?"));
    }

    /** Number 转 long，null 为 0 */
    private static long num(Object o) {
        return o == null ? 0 : ((Number) o).longValue();
    }

    /** 四舍五入到指定小数位，NaN 返回 null */
    private static Double round(Object o, int digits) {
        if (o == null) return null;
        double v = ((Number) o).doubleValue();
        if (Double.isNaN(v)) return null;
        double p = Math.pow(10, digits);
        return Math.round(v * p) / p;
    }

    /** 构建 Map 行（支持 null 值；避免 Map.of 的类型推断与 null 限制） */
    private static Map<String, Object> mapRow(Object... keysAndValues) {
        Map<String, Object> m = new LinkedHashMap<>();
        for (int i = 0; i < keysAndValues.length; i += 2) {
            m.put((String) keysAndValues[i], keysAndValues[i + 1]);
        }
        return m;
    }

}
