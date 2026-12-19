package io.ontoaxis.workshop.dto;

import java.util.Map;

/**
 * XY 图层固定的聚合函数引用。
 *
 * @param refId 函数标识，草稿未选时为空串
 * @param version 函数发布版本，草稿未选时为零
 * @param bindings 输入参数名称与值来源
 * @author 乌草坡
 * @since 0.1.0
 */
public record WorkshopLayerFunctionDTO(String refId, long version, Map<String, String> bindings) {

	/**
	 * 保留固定的参数映射，防止快照被修改。
	 */
	public WorkshopLayerFunctionDTO {
		bindings = Map.copyOf(bindings);
	}

	/**
	 * @param widget 原有函数组件
	 * @return 与图层共用的函数版本及参数引用
	 */
	public static WorkshopLayerFunctionDTO fromWidget(WorkshopWidgetDTO widget) {
		return new WorkshopLayerFunctionDTO(widget.refId(), widget.version(), widget.bindings());
	}

}
