package io.ontoaxis.wiki.dto;

/**
 * 向量空间由注册提供商、注册版本、模型名称和实际长度共同确定。
 *
 * @param providerId 提供商标识
 * @param version 注册版本
 * @param model 模型名称
 * @param values 单个文本的向量
 * @author 乌草坡
 * @since 0.1.0
 */
public record WikiEmbeddingDTO(String providerId, long version, String model, float[] values) {
	public WikiEmbeddingDTO {
		values = values.clone();
	}

	@Override
	public float[] values() {
		return values.clone();
	}

	@Override
	public String toString() {
		return "WikiEmbeddingDTO[redacted]";
	}
}
