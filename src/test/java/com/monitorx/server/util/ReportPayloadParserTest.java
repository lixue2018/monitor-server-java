package com.monitorx.server.util;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * {@link ReportPayloadParser} 单元测试。
 * 覆盖单条 JSON 对象、数组批量上报及空体边界情况。
 */
class ReportPayloadParserTest {

    private ReportPayloadParser parser;

    @BeforeEach
    void setUp() {
        parser = new ReportPayloadParser(new ObjectMapper());
    }

    /** 单条 JSON 对象应解析为仅含一条的列表 */
    @Test
    void parsesSingleObject() throws Exception {
        Object parsed = parser.parseBody("{\"type\":\"js_error\",\"message\":\"x\"}");
        List<Map<String, Object>> list = parser.toReportList(parsed);
        assertEquals(1, list.size());
        assertEquals("js_error", list.get(0).get("type"));
    }

    /** JSON 数组应解析为多条上报 */
    @Test
    void parsesArray() throws Exception {
        Object parsed = parser.parseBody("[{\"type\":\"a\"},{\"type\":\"b\"}]");
        assertEquals(2, parser.toReportList(parsed).size());
    }

    /** 空字符串或 null 解析结果应得到空列表 */
    @Test
    void emptyReturnsEmptyList() throws Exception {
        assertTrue(parser.toReportList(parser.parseBody("")).isEmpty());
        assertTrue(parser.toReportList(null).isEmpty());
    }
}
