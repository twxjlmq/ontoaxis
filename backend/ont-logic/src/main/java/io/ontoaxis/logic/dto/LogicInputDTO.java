package io.ontoaxis.logic.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

/**
 * 函数输入。
 *
 * @param name 输入名称
 * @param type 输入类型
 * @param description 输入说明
 * @param typeId 对象集合的已发布类型标识，普通参数省略
 * @author 乌草坡
 * @since 0.1.0
 */
public record LogicInputDTO(String name, String type, String description,
		@JsonInclude(JsonInclude.Include.NON_NULL) String typeId) {

	/**
	 * 普通输入无需关联对象类型。
	 * @param name 输入名称
	 * @param type 输入类型
	 * @param description 输入说明
	 */
	public LogicInputDTO(String name, String type, String description) {
		this(name, type, description, null);
	}

}
