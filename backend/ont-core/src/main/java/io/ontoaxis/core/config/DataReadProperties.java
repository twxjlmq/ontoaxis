package io.ontoaxis.core.config;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Positive;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

/**
 * 对象与关联同步共用的分批读取预算。由服务端配置，调用方只能缩小单次范围。 单次查询多读一行判断截断，因此行数必须留出一个计数位置。
 *
 * @param maxRows 单次读取允许交付的总行数
 * @param batchSize 同步消费者每批行数，受分批接口的单批容量限制
 * @param maxUniqueValues 单次读取所有唯一字段合计允许保存的值摘要数
 * @param maxBatchCharacters 单批值的总字符数
 * @param maxPages 单次 Trino 分批查询允许的响应页数
 * @param timeoutSeconds 分批查询总超时秒数
 * @author 乌草坡
 * @since 0.1.0
 */
@Validated
@ConfigurationProperties("ontoaxis.data-read")
public record DataReadProperties(@Positive @Max(Integer.MAX_VALUE - 1) @DefaultValue("100000") int maxRows,
		@Positive @Max(500) @DefaultValue("250") int batchSize, @Positive @DefaultValue("200000") int maxUniqueValues,
		@Positive @DefaultValue("2000000") int maxBatchCharacters, @Positive @DefaultValue("80") int maxPages,
		@Positive @DefaultValue("90") int timeoutSeconds) {
}
