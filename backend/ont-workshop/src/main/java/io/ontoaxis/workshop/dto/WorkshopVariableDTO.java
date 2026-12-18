package io.ontoaxis.workshop.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

/**
 * 应用变量。
 *
 * @param id 变量标识
 * @param name 变量名称
 * @param kind 变量类型
 * @param typeId 对象集合的对象类型标识，标量为空
 * @param value 标量初始值，集合为空
 * @param transform 变量转换，省略使用静态值或基础对象集合
 * @author 乌草坡
 * @since 0.1.0
 */
public record WorkshopVariableDTO(String id, String name, String kind, String typeId, String value,
		@JsonInclude(JsonInclude.Include.NON_NULL) WorkshopTransformDTO transform) {

	/**
	 * 创建旧版配置，省略可选的扩展字段。
	 * @param id 变量标识
	 * @param name 变量名称
	 * @param kind 变量类型
	 * @param typeId 对象集合的对象类型标识，标量为空
	 * @param value 标量初始值，集合为空
	 */
	public WorkshopVariableDTO(String id, String name, String kind, String typeId, String value) {
		this(id, name, kind, typeId, value, null);
	}

}
