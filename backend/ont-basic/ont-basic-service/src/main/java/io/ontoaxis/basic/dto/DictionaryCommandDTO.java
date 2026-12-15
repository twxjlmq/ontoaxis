package io.ontoaxis.basic.dto;

import java.util.List;

/**
 * 新增或整体替换字典定义及选项。
 *
 * @param code 稳定编码
 * @param name 字典名称
 * @param enabled 是否启用
 * @param sortOrder 显示顺序
 * @param items 选项列表
 * @param version 预期版本，创建时为空
 * @author 乌草坡
 * @since 0.1.0
 */
public record DictionaryCommandDTO(String code, String name, boolean enabled, int sortOrder,
		List<DictionaryItemDTO> items, Integer version) {
	public DictionaryCommandDTO {
		items = List.copyOf(items);
	}
}
