package com.monitorx.server.config;

import org.springframework.boot.web.embedded.tomcat.TomcatServletWebServerFactory;
import org.springframework.boot.web.server.WebServerFactoryCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * HTTP 请求体大小配置。
 * 将 Tomcat {@code maxPostSize} 设为 50MB，与 Node 版 bodyParser 限制对齐，避免大批量上报被拒。
 */
@Configuration
public class HttpBodyConfig {

    private static final int MAX_BODY_BYTES = 50 * 1024 * 1024;

    /** 定制 Tomcat 连接器，放宽 POST 体最大字节数 */
    @Bean
    public WebServerFactoryCustomizer<TomcatServletWebServerFactory> tomcatMaxPostSize() {
        return factory -> factory.addConnectorCustomizers(connector ->
                connector.setMaxPostSize(MAX_BODY_BYTES));
    }
}
