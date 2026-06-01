package com.monitorx.server.service;

import com.monitorx.server.entity.MonitorReport;
import com.monitorx.server.util.SlowApiLevelUtil;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.Expression;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import org.springframework.data.jpa.domain.Specification;

/**
 * 慢接口等级筛选的 JPA Specification 工厂。
 * 逻辑与 Node 版 {@code slowLevelDurationFilter} + {@code $or} 一致：优先匹配显式 slowLevel，否则按 duration 区间。
 */
public final class SlowLevelSpecifications {

    private SlowLevelSpecifications() {
    }

    /**
     * 按慢等级构建筛选条件；参数为空或未知等级时返回 null（表示不追加该条件）。
     */
    public static Specification<MonitorReport> slowLevelEquals(String slowLevel) {
        if (slowLevel == null || slowLevel.isBlank()) {
            return null;
        }
        if (SlowApiLevelUtil.durationRange(slowLevel) == null) {
            return null;
        }
        return (root, query, cb) -> slowLevelPredicate(root, cb, slowLevel);
    }

    /**
     * 组合谓词：status/category/data.slowLevel 显式等于目标等级，
     * 或 data.slowLevel 缺失时按 data.duration 落入对应毫秒区间。
     */
    private static Predicate slowLevelPredicate(Root<MonitorReport> root, CriteriaBuilder cb, String slowLevel) {
        Expression<String> dataJson = root.get("dataJson");
        Expression<String> dataSlowLevel = jsonUnquote(cb, jsonExtract(cb, dataJson, "$.slowLevel"));
        Expression<Long> duration = castUnsigned(cb, jsonUnquote(cb, jsonExtract(cb, dataJson, "$.duration")));

        Predicate byExplicit = cb.or(
                cb.equal(root.get("status"), slowLevel),
                cb.equal(root.get("category"), slowLevel),
                cb.equal(dataSlowLevel, slowLevel)
        );

        Predicate slowLevelAbsent = cb.or(
                cb.isNull(jsonExtract(cb, dataJson, "$.slowLevel")),
                cb.equal(dataSlowLevel, ""),
                cb.equal(dataSlowLevel, "null")
        );

        Predicate byDuration = durationMatch(cb, duration, slowLevel);
        return cb.or(byExplicit, cb.and(slowLevelAbsent, byDuration));
    }

    /** 各档位对应的 duration 毫秒区间（左闭右开或右闭，与 SlowApiLevelUtil 一致） */
    private static Predicate durationMatch(CriteriaBuilder cb, Expression<Long> duration, String level) {
        return switch (level) {
            case "mild" -> cb.and(
                    cb.greaterThanOrEqualTo(duration, 1000L),
                    cb.lessThan(duration, 3000L)
            );
            case "moderate" -> cb.and(
                    cb.greaterThanOrEqualTo(duration, 3000L),
                    cb.lessThan(duration, 5000L)
            );
            case "slow" -> cb.and(
                    cb.greaterThanOrEqualTo(duration, 5000L),
                    cb.lessThanOrEqualTo(duration, 10000L)
            );
            case "critical" -> cb.greaterThan(duration, 10000L);
            default -> cb.disjunction();
        };
    }

    /** 调用 MySQL JSON_EXTRACT */
    private static Expression<String> jsonExtract(CriteriaBuilder cb, Expression<String> json, String path) {
        return cb.function("JSON_EXTRACT", String.class, json, cb.literal(path));
    }

    /** 调用 MySQL JSON_UNQUOTE */
    private static Expression<String> jsonUnquote(CriteriaBuilder cb, Expression<String> expr) {
        return cb.function("JSON_UNQUOTE", String.class, expr);
    }

    /** MySQL: CAST(JSON_UNQUOTE(...) AS UNSIGNED) */
    private static Expression<Long> castUnsigned(CriteriaBuilder cb, Expression<String> expr) {
        return cb.function("CAST", Long.class, expr, cb.literal(Long.class));
    }
}
