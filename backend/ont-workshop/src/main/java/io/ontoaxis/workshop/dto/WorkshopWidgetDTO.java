package io.ontoaxis.workshop.dto;

import java.util.List;
import java.util.Map;

import com.fasterxml.jackson.annotation.JsonInclude;

/**
 * 分区组件。
 *
 * @param id 组件标识
 * @param name 组件名称
 * @param kind 组件类型
 * @param source 对象集合变量标识，未绑定为空
 * @param fields 按显示顺序指定的属性编码
 * @param text 静态文本，未使用为空
 * @param refId 函数、动作或助手标识，未绑定为空
 * @param version 函数、动作或助手发布版本，未绑定为零
 * @param bindings 函数参数或助手输入名称与值来源
 * @param events 按顺序执行的界面事件，省略或空表示无事件
 * @param control 可选的输入控件配置
 * @param buttons 按钮组列表，省略表示无按钮
 * @param analysis 可选的透视表及图表聚合配置
 * @param selection 多选结果写入的对象集合标识
 * @param resultVariable 用于接收函数或助手结果的可写变量
 * @author 乌草坡
 * @since 0.1.0
 */
public record WorkshopWidgetDTO(String id, String name, String kind, String source, List<String> fields, String text,
		String refId, long version, Map<String, String> bindings,
		@JsonInclude(JsonInclude.Include.NON_EMPTY) List<WorkshopEventDTO> events,
		@JsonInclude(JsonInclude.Include.NON_NULL) WorkshopControlDTO control,
		@JsonInclude(JsonInclude.Include.NON_EMPTY) List<WorkshopButtonDTO> buttons,
		@JsonInclude(JsonInclude.Include.NON_NULL) WorkshopAnalysisDTO analysis,
		@JsonInclude(JsonInclude.Include.NON_EMPTY) String selection,
		@JsonInclude(JsonInclude.Include.NON_EMPTY) String resultVariable) {

	/** 未绑定函数输出的旧版组件。 */
	public WorkshopWidgetDTO(String id, String name, String kind, String source, List<String> fields, String text,
			String refId, long version, Map<String, String> bindings, List<WorkshopEventDTO> events,
			WorkshopControlDTO control, List<WorkshopButtonDTO> buttons, WorkshopAnalysisDTO analysis,
			String selection) {
		this(id, name, kind, source, fields, text, refId, version, bindings, events, control, buttons, analysis,
				selection, "");
	}

	/**
	 * 固定集合，防止校验后的配置被修改。
	 */
	public WorkshopWidgetDTO {
		fields = List.copyOf(fields);
		bindings = Map.copyOf(bindings);
		resultVariable = resultVariable == null ? "" : resultVariable;
		selection = selection == null ? "" : selection;
		buttons = buttons == null ? List.of() : List.copyOf(buttons);
		events = events == null ? List.of() : List.copyOf(events);
	}

	/**
	 * 保留已有事件配置，省略新版控件专用字段。
	 */
	public WorkshopWidgetDTO(String id, String name, String kind, String source, List<String> fields, String text,
			String refId, long version, Map<String, String> bindings, List<WorkshopEventDTO> events) {
		this(id, name, kind, source, fields, text, refId, version, bindings, events, null, List.of(), null, "");
	}

	/**
	 * 创建旧版配置，省略可选的扩展字段。
	 * @param id 组件标识
	 * @param name 组件名称
	 * @param kind 组件类型
	 * @param source 对象集合变量标识，未绑定为空
	 * @param fields 按显示顺序指定的属性编码
	 * @param text 静态文本，未使用为空
	 * @param refId 函数、动作或助手标识，未绑定为空
	 * @param version 函数、动作或助手发布版本，未绑定为零
	 * @param bindings 函数参数或助手输入名称与值来源
	 */
	public WorkshopWidgetDTO(String id, String name, String kind, String source, List<String> fields, String text,
			String refId, long version, Map<String, String> bindings) {
		this(id, name, kind, source, fields, text, refId, version, bindings, List.of());
	}

}
