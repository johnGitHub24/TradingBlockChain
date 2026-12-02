package com.trading.blockchain.config;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

/**
 * 【職責】應用 Bean：密碼編碼與設定屬性。
 */
@Configuration
@EnableConfigurationProperties({TradingProperties.class, ChainProperties.class})
public class AppConfig {

    /**
     * BCrypt 密碼編碼器。
     */
    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }
}
