package io.ontoaxis.basic.dto;

import java.util.List;

/**
 * 新增或修改字典节点及直接下级。
 *
 * @param code 稳定编码
 * @param name 字典名称
 * @param enabled 是否启用
 * @param sortOrder 显示顺序
 * @param parentId 上级标识，根节点为空
 * @param remark 备注
 * @param children 新增或修改的直接下级
 * @author 乌草坡
 * @since 0.1.0
 */
public record DictionaryCommandDTO(String code, String name, boolean enabled, int sortOrder, String parentId,
		String remark, List<Child> children) {

	/** 单次保存的变更数上限，不限制字典容量。 */
	public static final int MAX_CHANGES = 100;

	public DictionaryCommandDTO {
		children = List.copyOf(children);
	}

	/**
	 * 单节点保存。
	 * @param code 编码
	 * @param name 名称
	 * @param enabled 是否启用
	 * @param sortOrder 排序
	 * @param parentId 上级
	 * @param remark 备注
	 */
	public DictionaryCommandDTO(String code, String name, boolean enabled, int sortOrder, String parentId,
			String remark) {
		this(code, name, enabled, sortOrder, parentId, remark, List.of());
	}

	/**
	 * 直接下级的变更，上级由保存用例确定。
	 *
	 * @param id 已有节点标识，新增为空
	 * @param code 编码
	 * @param name 名称
	 * @param enabled 是否启用
	 * @param sortOrder 排序
	 * @param remark 备注
	 * @author 乌草坡
	 * @since 0.1.0
	 */
	public record Child(String id, String code, String name, boolean enabled, int sortOrder, String remark) {
	}

}
