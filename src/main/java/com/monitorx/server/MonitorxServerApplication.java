package com.monitorx.server;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * monitor-server-java 应用启动入口。
 * 加载 Spring Boot 自动配置及本模块全部 Controller、Service、Repository 等组件。
 */
@SpringBootApplication
public class MonitorxServerApplication {

    /** 启动嵌入式 Web 服务与 Spring 容器 */
    public static void main(String[] args) {
        SpringApplication.run(MonitorxServerApplication.class, args);
    }
}
