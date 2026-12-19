package io.ontoaxis.llm.service;

/**
 * 嵌入模型调用端口。调用者负责核验数据来源、征得本次外发确认并管理索引。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@FunctionalInterface
public interface EmbeddingGateway {

	/**
	 * @param providerId 已登记模型提供商
	 * @param version 提供商注册版本
	 * @param model 已授权模型
	 * @param text 本次获准发送的文本
	 * @return 有限、非零的单个文本向量
	 */
	float[] embed(String providerId, long version, String model, String text);

}
