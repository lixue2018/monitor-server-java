package com.monitorx.server.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * Web MVC 配置：按 {@code monitorx.cors-enabled} 开关注册全局 CORS 规则。
 */
@Configuration
public class WebConfig implements WebMvcConfigurer {

    @Value("${monitorx.cors-enabled:true}")
    private boolean corsEnabled;

    /**
     * 启用跨域时允许任意来源、方法、请求头，并支持携带 Cookie（与前端控制台联调）。
     * 关闭开关时不注册任何 CORS 映射。
     */
    @Override
    public void addCorsMappings(CorsRegistry registry) {
        if (!corsEnabled) {
            return;
        }
        registry.addMapping("/**")
                .allowedOriginPatterns("*")
                .allowedMethods("*")
                .allowedHeaders("*")
                .allowCredentials(true);
    }
}
