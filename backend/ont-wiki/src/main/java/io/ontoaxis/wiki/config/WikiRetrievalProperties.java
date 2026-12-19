package io.ontoaxis.wiki.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * 统一约束在用模型空间的维度和召回门槛，防止模型静默变更产生不可比较的索引。
 *
 * @param dimensions 部署所选嵌入模型的输出维度
 * @param minimumSimilarity 参与排名的最小余弦相似度
 * @param maxChunks 每个版本建索引允许的最大模型请求次数
 * @author 乌草坡
 * @since 0.1.0
 */
@ConfigurationProperties("ontoaxis.wiki.retrieval")
public record WikiRetrievalProperties(@DefaultValue("1536") int dimensions,
		@DefaultValue("0.2") double minimumSimilarity, @DefaultValue("16") int maxChunks) {
	/** 应用装配时拒绝无效的维度和阈值。 */
	public WikiRetrievalProperties {
		if (maxChunks < 1 || maxChunks > 64)
			throw new IllegalArgumentException("全文索引调用上限应在 1 到 64 之间");
		if (dimensions < 1 || dimensions > 16000 || !Double.isFinite(minimumSimilarity) || minimumSimilarity <= 0
				|| minimumSimilarity > 1)
			throw new IllegalArgumentException("知识检索维度必须在 1 到 16000 之间，相似度阈值须大于零且不超过 1");
	}
}
