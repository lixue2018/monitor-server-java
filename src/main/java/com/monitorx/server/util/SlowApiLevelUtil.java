package com.monitorx.server.util;

import java.util.Map;

/**
 * 慢接口耗时档位工具。
 * 根据 duration（毫秒）解析 mild/moderate/slow/critical，并提供中文标签与区间定义（与 Node 筛选逻辑一致）。
 */
public final class SlowApiLevelUtil {

    /** 档位 → 控制台展示用中文标签 */
    public static final Map<String, String> LABELS = Map.of(
            "mild", "偏慢 (1s-3s)",
            "moderate", "较慢 (3s-5s)",
            "slow", "慢 (5s-10s)",
            "critical", "严重慢 (>10s)"
    );

    private SlowApiLevelUtil() {
    }

    /**
     * 根据耗时解析慢等级；&lt;1s 返回 null（不算慢接口）。
     */
    public static String resolve(Long duration) {
        if (duration == null || duration < 1000) return null;
        if (duration < 3000) return "mild";
        if (duration < 5000) return "moderate";
        if (duration <= 10000) return "slow";
        return "critical";
    }

    /**
     * 返回档位对应的耗时区间 [min, max]（毫秒），供筛选与单元测试使用。
     * 未知档位返回 null。
     */
    public static long[] durationRange(String level) {
        return switch (level) {
            case "mild" -> new long[]{1000, 3000};
            case "moderate" -> new long[]{3000, 5000};
            case "slow" -> new long[]{5000, 10000};
            case "critical" -> new long[]{10001, Long.MAX_VALUE};
            default -> null;
        };
    }
}
