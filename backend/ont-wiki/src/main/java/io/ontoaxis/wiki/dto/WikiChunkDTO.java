package io.ontoaxis.wiki.dto;

/**
 * 建索引期间短暂持有的已确认片段与模型向量，不复制发布正文到索引表。
 *
 * @param passage 片段及其原文位置
 * @param embedding 模型空间与片段向量
 * @author 乌草坡
 * @since 0.1.0
 */
public record WikiChunkDTO(WikiPassageDTO passage, WikiEmbeddingDTO embedding) {
	@Override
	public String toString() {
		return "WikiChunkDTO[redacted]";
	}
}
