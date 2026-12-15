package io.ontoaxis.basic.dto;

import java.util.List;

/**
 * 字典定义及同一版本的全部选项。
 *
 * @param id 字典标识
 * @param code 稳定编码
 * @param name 字典名称
 * @param enabled 是否启用
 * @param sortOrder 显示顺序
 * @param items 选项列表
 * @param publishedVersion 最近发布版本，零表示尚未发布
 * @param version 字典版本
 * @author 乌草坡
 * @since 0.1.0
 */
public record DictionaryDTO(String id, String code, String name, boolean enabled, int sortOrder,
		List<DictionaryItemDTO> items, int publishedVersion, int version) {
	public DictionaryDTO {
		items = List.copyOf(items);
	}
}
