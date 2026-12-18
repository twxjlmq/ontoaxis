package io.ontoaxis.logic.config;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

/**
 * Logic 单次求值及进程内并发限制。以一次求值累计处理量限制中间值和调试结果。
 *
 * @param timeoutMs 运行时限，毫秒
 * @param maxDepth 输入到输出允许经过的最长计算路径
 * @param maxItems 单个集合元素上限
 * @param maxCharacters 输入、常量和每个中间结果合计允许的字符数
 * @param maxConcurrency 同时执行的求值数量，超出后立即拒绝
 * @author 乌草坡
 * @since 0.1.0
 */
@Validated
@ConfigurationProperties("ontoaxis.logic")
public record LogicProperties(@DefaultValue("2000") @Min(1) @Max(30000) int timeoutMs,
		@DefaultValue("16") @Min(1) @Max(128) int maxDepth, @DefaultValue("1000") @Min(1) @Max(10000) int maxItems,
		@DefaultValue("100000") @Min(1) @Max(1000000) int maxCharacters,
		@DefaultValue("8") @Min(1) @Max(128) int maxConcurrency) {
}
