package io.ontoaxis.workshop.dto;

import java.util.List;

import com.fasterxml.jackson.annotation.JsonInclude;

/**
 * 页面分区。
 *
 * @param id 分区标识
 * @param name 分区名称
 * @param columns 布局列数，1 至 4
 * @param widgets 按顺序排列的组件
 * @param layout 分区布局，省略使用普通分区
 * @author 乌草坡
 * @since 0.1.0
 */
public record WorkshopSectionDTO(String id, String name, int columns, List<WorkshopWidgetDTO> widgets,
		@JsonInclude(JsonInclude.Include.NON_NULL) WorkshopLayoutDTO layout) {

	/**
	 * 固定集合，防止校验后的配置被修改。
	 */
	public WorkshopSectionDTO {
		widgets = List.copyOf(widgets);
	}

	/**
	 * 创建旧版配置，省略可选的扩展字段。
	 * @param id 分区标识
	 * @param name 分区名称
	 * @param columns 布局列数，1 至 4
	 * @param widgets 按顺序排列的组件
	 */
	public WorkshopSectionDTO(String id, String name, int columns, List<WorkshopWidgetDTO> widgets) {
		this(id, name, columns, widgets, null);
	}

}
