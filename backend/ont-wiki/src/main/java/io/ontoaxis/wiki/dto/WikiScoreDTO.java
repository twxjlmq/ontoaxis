package io.ontoaxis.wiki.dto;

/**
 * 已通过授权且至少一路命中的候选词条。
 *
 * @param id 词条标识
 * @param release 生效发布版本
 * @param keyword 词法匹配级别，未命中为零
 * @param distance 余弦距离，不属于当前向量空间则为空
 * @param chunk 分块序号，未分块为零
 * @param page PDF 页码，普通文本为零
 * @param start 摘录起点，从零起的原文码点
 * @param end 摘录结束边界，不含该位置
 * @param exact 片段是否包含完整检索词
 * @author 乌草坡
 * @since 0.1.0
 */
public record WikiScoreDTO(String id, long release, int keyword, Double distance, int chunk, int page, int start,
		int end, boolean exact) {
}
