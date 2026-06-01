package com.monitorx.server.service;

import com.monitorx.server.entity.MonitorProject;
import com.monitorx.server.entity.MonitorReport;
import com.monitorx.server.repository.MonitorProjectRepository;
import com.monitorx.server.repository.MonitorReportRepository;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 监控上报领域服务。
 * 负责入库、分页查询、筛选删除，以及兼容旧版 web-see 的列表查询。
 */
@Service
public class ReportService {

    private final MonitorReportRepository reportRepository;
    private final MonitorProjectRepository projectRepository;
    private final ReportNormalizeService normalizeService;

    public ReportService(MonitorReportRepository reportRepository,
                         MonitorProjectRepository projectRepository,
                         ReportNormalizeService normalizeService) {
        this.reportRepository = reportRepository;
        this.projectRepository = projectRepository;
        this.normalizeService = normalizeService;
    }

    /**
     * 批量保存上报：规范化后写入 monitor_report，并按 apikey 更新 monitor_project 计数。
     *
     * @return 实际写入条数
     */
    @Transactional
    public int saveReports(List<Map<String, Object>> list) {
        List<MonitorReport> docs = list.stream().map(normalizeService::normalize).toList();
        reportRepository.saveAll(docs);
        docs.stream().map(MonitorReport::getApikey).filter(k -> k != null && !k.isBlank()).distinct()
                .forEach(this::touchProject);
        return docs.size();
    }

    /**
     * 查找或创建项目记录，递增上报计数并刷新最后上报时间。
     */
    private void touchProject(String apikey) {
        MonitorProject p = projectRepository.findByApikey(apikey).orElseGet(() -> {
            MonitorProject n = new MonitorProject();
            n.setApikey(apikey);
            n.setName(apikey);
            n.setReportCount(0L);
            return n;
        });
        p.setReportCount(p.getReportCount() + 1);
        p.setLastReportAt(Instant.now());
        projectRepository.save(p);
    }

    /**
     * 分页查询上报列表。
     * 组合通用筛选条件与慢接口等级 Spec，结果经 {@link ReportViewMapper} 转为前端视图。
     */
    public Map<String, Object> list(int page, int size, String typesParam, String type, String category,
                                    String apikey, String keyword, String slowLevel,
                                    Long startTime, Long endTime) {
        Specification<MonitorReport> spec = Specification.where(buildSpec(typesParam, type, category, apikey, keyword, startTime, endTime));
        Specification<MonitorReport> slowSpec = SlowLevelSpecifications.slowLevelEquals(slowLevel);
        if (slowSpec != null) {
            spec = spec.and(slowSpec);
        }
        Page<MonitorReport> p = reportRepository.findAll(spec,
                PageRequest.of(Math.max(page - 1, 0), size, Sort.by(Sort.Direction.DESC, "ts")));
        List<Map<String, Object>> list = p.getContent().stream().map(ReportViewMapper::toView).toList();
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("list", list);
        result.put("total", p.getTotalElements());
        result.put("page", page);
        result.put("size", size);
        return result;
    }

    /**
     * 构建列表查询的 JPA Specification（不含 slowLevel；slowLevel 由 {@link SlowLevelSpecifications} 追加）。
     */
    private Specification<MonitorReport> buildSpec(String typesParam, String type, String category,
                                                   String apikey, String keyword,
                                                   Long startTime, Long endTime) {
        return (root, query, cb) -> {
            List<Predicate> preds = new ArrayList<>();
            if (typesParam != null && !typesParam.isBlank()) {
                List<String> types = Arrays.stream(typesParam.split(",")).map(String::trim).filter(s -> !s.isEmpty()).toList();
                if (!types.isEmpty()) preds.add(root.get("type").in(types));
            } else if (type != null && !type.isBlank()) {
                preds.add(cb.equal(root.get("type"), type));
            }
            if (category != null && !category.isBlank()) {
                preds.add(cb.equal(root.get("category"), category));
            }
            if (apikey != null && !apikey.isBlank() && !"all".equals(apikey)) {
                preds.add(cb.equal(root.get("apikey"), apikey));
            }
            if (startTime != null) preds.add(cb.greaterThanOrEqualTo(root.get("ts"), startTime));
            if (endTime != null) preds.add(cb.lessThanOrEqualTo(root.get("ts"), endTime));

            if (keyword != null && !keyword.isBlank()) {
                String like = "%" + keyword + "%";
                preds.add(cb.or(
                        cb.like(root.get("message"), like),
                        cb.like(root.get("url"), like),
                        cb.like(root.get("pageUrl"), like),
                        cb.like(root.get("stack"), like)
                ));
            }
            return cb.and(preds.toArray(new Predicate[0]));
        };
    }

    /** 按主键查询单条，转为视图 Map */
    public Optional<Map<String, Object>> getDetail(Long id) {
        return reportRepository.findById(id).map(ReportViewMapper::toView);
    }

    /** 按主键删除单条 */
    @Transactional
    public void delete(Long id) {
        reportRepository.deleteById(id);
    }

    /** 批量删除：将字符串 id 转为 Long 后执行 IN 删除 */
    @Transactional
    public void batchDelete(List<String> ids) {
        List<Long> longIds = ids.stream().map(Long::parseLong).collect(Collectors.toList());
        reportRepository.deleteByIds(longIds);
    }

    /**
     * 旧接口：错误类上报列表（排除 performance、recordScreen）。
     * 最多 500 条，按 ts 倒序。
     */
    public List<Map<String, Object>> getErrorList(String apikey) {
        Specification<MonitorReport> spec = (root, q, cb) -> {
            List<Predicate> preds = new ArrayList<>();
            preds.add(cb.not(root.get("type").in("performance", "recordScreen")));
            if (apikey != null && !apikey.isBlank()) preds.add(cb.equal(root.get("apikey"), apikey));
            return cb.and(preds.toArray(new Predicate[0]));
        };
        return reportRepository.findAll(spec, PageRequest.of(0, 500, Sort.by(Sort.Direction.DESC, "ts")))
                .getContent().stream().map(ReportViewMapper::toView).toList();
    }

    /** 旧接口：按录屏 ID 查询（列字段或 JSON 内 recordScreenId 灵活匹配） */
    public List<Map<String, Object>> getRecordScreen(String id) {
        return reportRepository.findByRecordScreenIdFlexible(id).stream()
                .map(ReportViewMapper::toView).toList();
    }
}
