package com.trading.blockchain.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.ViewControllerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * 【職責】同埠 Demo 靜態目錄 URL → 實際 HTML。
 * <p>【技巧】只用 redirect；禁止自訂 ResourceHandler 覆蓋 /docs/**。
 */
@Configuration
public class DemoStaticConfig implements WebMvcConfigurer {

    @Override
    public void addViewControllers(ViewControllerRegistry registry) {
        registry.addRedirectViewController("/blueprint", "/blueprint/index.html");
        registry.addRedirectViewController("/blueprint/", "/blueprint/index.html");
        registry.addRedirectViewController("/docs", "/docs/architecture.html");
        registry.addRedirectViewController("/docs/", "/docs/architecture.html");
        registry.addRedirectViewController("/docs/reports/unit", "/docs/reports/unit/index.html");
        registry.addRedirectViewController("/docs/reports/unit/", "/docs/reports/unit/index.html");
        registry.addRedirectViewController("/docs/reports/integration", "/docs/reports/integration/index.html");
        registry.addRedirectViewController("/docs/reports/integration/", "/docs/reports/integration/index.html");
        registry.addRedirectViewController("/manual", "/manual/%E6%93%8D%E4%BD%9C%E6%89%8B%E5%86%8A.html");
        registry.addRedirectViewController("/manual/", "/manual/%E6%93%8D%E4%BD%9C%E6%89%8B%E5%86%8A.html");
    }
}
