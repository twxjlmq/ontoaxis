package io.ontoaxis.object.config;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

/**
 * 图投影连接与资源边界。禁用时无需提供凭据。
 *
 * @param enabled 是否启用图库
 * @param uri 受信任的 Bolt 连接地址
 * @param username 登录名
 * @param password 由部署环境提供的密码
 * @param database 独立的投影数据库
 * @param batchSize 单次事件批次上限
 * @param maxPaths 单次允许的候选路径数
 * @param timeoutSeconds 连接及查询超时秒数
 * @author 乌草坡
 * @since 0.1.0
 */
@Validated
@ConfigurationProperties("ontoaxis.graph")
public record GraphProperties(boolean enabled, @DefaultValue("bolt://localhost:7687") String uri,
		@DefaultValue("neo4j") String username, String password, @DefaultValue("neo4j") String database,
		@DefaultValue("500") @Min(1) @Max(5000) int batchSize, @DefaultValue("5000") @Min(1) @Max(50000) int maxPaths,
		@DefaultValue("5") @Min(1) @Max(60) int timeoutSeconds) {
	@Override
	public String toString() {
		return "GraphProperties[enabled=" + enabled + ",batchSize=" + batchSize + ",maxPaths=" + maxPaths + "]";
	}
}
