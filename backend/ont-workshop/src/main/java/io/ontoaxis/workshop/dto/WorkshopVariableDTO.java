package io.ontoaxis.workshop.dto;

import java.util.List;

import com.fasterxml.jackson.annotation.JsonInclude;

/**
 * 应用变量。
 *
 * @param id 变量标识
 * @param name 变量名称
 * @param kind 变量类型
 * @param typeId 对象集合的对象类型标识，标量为空
 * @param value 标量初始值，集合和数组为空
 * @param transform 变量转换，省略使用静态值或基础对象集合
 * @param values 字符串数组初始选项，省略为空数组
 * @param savedSetId 已保存的基础对象集合标识
 * @param savedSetVersion 固定的集合版本
 * @author 乌草坡
 * @since 0.1.0
 */
public record WorkshopVariableDTO(String id, String name, String kind, String typeId, String value,
		@JsonInclude(JsonInclude.Include.NON_NULL) WorkshopTransformDTO transform,
		@JsonInclude(JsonInclude.Include.NON_NULL) List<String> values,
		@JsonInclude(JsonInclude.Include.NON_EMPTY) String savedSetId,
		@JsonInclude(JsonInclude.Include.NON_NULL) Long savedSetVersion) {

	/** 保留没有集合来源的变量配置。 */
	public WorkshopVariableDTO(String id, String name, String kind, String typeId, String value,
			WorkshopTransformDTO transform, List<String> values) {
		this(id, name, kind, typeId, value, transform, values, "", null);
	}

	/**
	 * 创建旧版配置，省略可选的扩展字段。
	 * @param id 变量标识
	 * @param name 变量名称
	 * @param kind 变量类型
	 * @param typeId 对象集合的对象类型标识，标量为空
	 * @param value 标量初始值，集合和数组为空
	 */
	public WorkshopVariableDTO(String id, String name, String kind, String typeId, String value) {
		this(id, name, kind, typeId, value, null);
	}

	/**
	 * 沿用未配置扩展选项的组件定义。
	 * @param id 变量标识
	 * @param name 变量名称
	 * @param kind 变量类型
	 * @param typeId 对象集合的对象类型标识，标量为空
	 * @param value 标量初始值，集合和数组为空
	 * @param transform 变量转换，省略使用静态值或基础对象集合
	 */
	public WorkshopVariableDTO(String id, String name, String kind, String typeId, String value,
			WorkshopTransformDTO transform) {
		this(id, name, kind, typeId, value, transform, null);
	}

	/**
	 * 保存数组快照，避免后续编辑改变初始值。
	 */
	public WorkshopVariableDTO {
		savedSetId = savedSetId == null ? "" : savedSetId;
		if (values != null)
			values = List.copyOf(values);
	}

}
