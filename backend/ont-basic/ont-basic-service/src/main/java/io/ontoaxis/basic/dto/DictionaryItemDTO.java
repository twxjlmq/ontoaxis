package io.ontoaxis.basic.dto;

/**
 * 单个字典选项，提交新增项时不指定标识。
 *
 * @param id 已有选项标识，新增时为空
 * @param code 稳定选项编码
 * @param name 选项名称
 * @param enabled 是否启用
 * @param sortOrder 显示顺序
 * @param parentCode 上级选项编码，空值表示一级选项
 * @author 乌草坡
 * @since 0.1.0
 */
public record DictionaryItemDTO(String id, String code, String name, boolean enabled, int sortOrder,
		String parentCode) {
}
