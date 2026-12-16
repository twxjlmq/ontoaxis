package io.ontoaxis.basic.dto;

/**
 * 新增或修改单个字典节点。
 *
 * @param code 稳定编码
 * @param name 字典名称
 * @param enabled 是否启用
 * @param sortOrder 显示顺序
 * @param parentId 上级标识，根节点为空
 * @param remark 备注
 * @author 乌草坡
 * @since 0.1.0
 */
public record DictionaryCommandDTO(String code, String name, boolean enabled, int sortOrder, String parentId,
		String remark) {
}
