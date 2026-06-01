package com.monitorx.server.util;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * {@link SlowApiLevelUtil} 单元测试。
 * 验证各耗时档位边界与 durationRange 与 Node 版区间一致。
 */
class SlowApiLevelUtilTest {

    /** 验证 resolve 在各毫秒边界上的档位划分 */
    @Test
    void resolveLevels() {
        assertNull(SlowApiLevelUtil.resolve(999L));
        assertEquals("mild", SlowApiLevelUtil.resolve(1000L));
        assertEquals("mild", SlowApiLevelUtil.resolve(2999L));
        assertEquals("moderate", SlowApiLevelUtil.resolve(3000L));
        assertEquals("slow", SlowApiLevelUtil.resolve(10000L));
        assertEquals("critical", SlowApiLevelUtil.resolve(10001L));
    }

    /** 验证已知档位的 durationRange；非法档位返回 null */
    @Test
    void durationRangeKnownLevels() {
        assertArrayEquals(new long[]{1000, 3000}, SlowApiLevelUtil.durationRange("mild"));
        assertArrayEquals(new long[]{5000, 10000}, SlowApiLevelUtil.durationRange("slow"));
        assertNull(SlowApiLevelUtil.durationRange("invalid"));
    }
}
