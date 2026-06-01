package com.monitorx.server;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

/**
 * Spring Boot 应用上下文加载冒烟测试。
 * 使用 test profile（见 application-test.yml），验证主配置与 Bean 能正常启动。
 */
@SpringBootTest
@ActiveProfiles("test")
class MonitorxServerApplicationTests {

    /** 仅校验 ApplicationContext 能成功加载，无额外断言 */
    @Test
    void contextLoads() {
    }
}
