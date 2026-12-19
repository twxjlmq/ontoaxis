package io.ontoaxis.automation.config;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

/**
 * 自动化单次领取量、轮询间隔、租约和失败恢复限制。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Validated
@ConfigurationProperties("ontoaxis.automation")
public record AutomationProperties(@DefaultValue("2000") @Min(100) @Max(3600000) int pollMs,
		@DefaultValue("20") @Min(1) @Max(500) int batchSize, @DefaultValue("90") @Min(5) @Max(3600) int leaseSeconds,
		@DefaultValue("3") @Min(1) @Max(20) int maxAttempts, @DefaultValue("30") @Min(1) @Max(86400) int retrySeconds,
		@DefaultValue("1000") @Min(1) @Max(10000) int memberLimit) {
}
