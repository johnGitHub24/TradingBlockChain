package com.trading.blockchain.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * 【職責】啟用 @Scheduled（OutboxRelay）。
 */
@Configuration
@EnableScheduling
public class SchedulingConfig {
}
