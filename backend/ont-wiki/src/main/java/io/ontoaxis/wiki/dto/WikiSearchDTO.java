package io.ontoaxis.wiki.dto;

/**
 * 词条检索条件。
 *
 * @param q 关键词
 * @param topic 目录主题
 * @param category 类别
 * @param status 工作状态
 * @param reference 反向查询的业务资源，空表示不限制
 * @param published 仅查生效发布
 * @author 乌草坡
 * @since 0.1.0
 */
public record WikiSearchDTO(String q, String topic, String category, String status, WikiReferenceDTO reference,
		boolean published) {
}
