package io.ontoaxis.workshop.vo;

import java.util.List;
import java.util.Map;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import com.fasterxml.jackson.annotation.JsonAnySetter;
import com.fasterxml.jackson.annotation.JsonInclude;
import io.ontoaxis.core.validation.EnumValue;
import io.ontoaxis.workshop.dto.WorkshopWidgetDTO;
import io.ontoaxis.workshop.enums.WorkshopWidgetKind;
import io.swagger.v3.oas.annotations.media.Schema;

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
@Schema(description = "分区组件")
public record WorkshopWidgetVO(
		@NotNull @Pattern(regexp = "[A-Za-z][A-Za-z0-9_-]{0,63}") @Schema(description = "组件标识",
				requiredMode = Schema.RequiredMode.REQUIRED) String id,
		@NotBlank @Size(max = 100) @Schema(description = "组件名称",
				requiredMode = Schema.RequiredMode.REQUIRED) String name,
		@NotNull @EnumValue(enumClass = WorkshopWidgetKind.class) @Schema(description = "组件类型",
				requiredMode = Schema.RequiredMode.REQUIRED, implementation = WorkshopWidgetKind.class) String kind,
		@NotNull @Size(max = 64) @Schema(description = "对象集合变量标识，未绑定为空",
				requiredMode = Schema.RequiredMode.REQUIRED) String source,
		@NotNull @Size(max = 100) @Schema(description = "按显示顺序指定的属性编码",
				requiredMode = Schema.RequiredMode.REQUIRED) List<@NotBlank @Size(max = 128) String> fields,
		@NotNull @Size(max = 8192) @Schema(description = "静态文本，未使用为空",
				requiredMode = Schema.RequiredMode.REQUIRED) String text,
		@NotNull @Pattern(regexp = "(?:[0-9a-fA-F]{8}(?:-[0-9a-fA-F]{4}){3}-[0-9a-fA-F]{12})?") @Schema(
				description = "函数、动作或助手标识，未绑定为空", requiredMode = Schema.RequiredMode.REQUIRED) String refId,
		@NotNull @PositiveOrZero @Schema(description = "函数、动作或助手发布版本，未绑定为零",
				requiredMode = Schema.RequiredMode.REQUIRED) Long version,
		@NotNull @Size(max = 64) @Schema(description = "函数参数或助手输入名称与值来源",
				requiredMode = Schema.RequiredMode.REQUIRED) Map<@NotBlank @Size(max = 128) String, @NotNull @Size(
						max = 8192) String> bindings,
		@JsonInclude(JsonInclude.Include.NON_EMPTY) @Size(max = 20) @Schema(description = "按顺序执行的界面事件，省略或空表示无事件",
				requiredMode = Schema.RequiredMode.NOT_REQUIRED) List<@NotNull @Valid WorkshopEventVO> events,
		@JsonInclude(JsonInclude.Include.NON_NULL) @Valid @Schema(description = "输入控件配置",
				requiredMode = Schema.RequiredMode.NOT_REQUIRED) WorkshopControlVO control,
		@JsonInclude(JsonInclude.Include.NON_EMPTY) @Size(max = 12) @Schema(description = "按钮组列表",
				requiredMode = Schema.RequiredMode.NOT_REQUIRED) List<@NotNull @Valid WorkshopButtonVO> buttons,
		@JsonInclude(JsonInclude.Include.NON_NULL) @Valid @Schema(description = "聚合配置",
				requiredMode = Schema.RequiredMode.NOT_REQUIRED) WorkshopAnalysisVO analysis,
		@JsonInclude(JsonInclude.Include.NON_EMPTY) @Size(max = 64) @Schema(description = "多选结果写入的对象集合标识",
				requiredMode = Schema.RequiredMode.NOT_REQUIRED) String selection,
		@JsonInclude(JsonInclude.Include.NON_EMPTY) @Size(max = 64) @Schema(description = "接收函数或助手结果的可写变量",
				requiredMode = Schema.RequiredMode.NOT_REQUIRED) String resultVariable) {

	/**
	 * @param item 分区组件快照
	 * @return 接口展示值
	 */
	public static WorkshopWidgetVO from(WorkshopWidgetDTO item) {
		return new WorkshopWidgetVO(item.id(), item.name(), item.kind(), item.source(), item.fields(), item.text(),
				item.refId(), item.version(), item.bindings(),
				item.events().stream().map(WorkshopEventVO::from).toList(),
				item.control() == null ? null : WorkshopControlVO.from(item.control()),
				item.buttons().stream().map(WorkshopButtonVO::from).toList(),
				item.analysis() == null ? null : WorkshopAnalysisVO.from(item.analysis()), item.selection(),
				item.resultVariable());
	}

	/**
	 * @return 校验后交给应用服务的分区组件
	 */
	public WorkshopWidgetDTO toDTO() {
		return new WorkshopWidgetDTO(id, name, kind, source, fields, text, refId, version, bindings,
				events == null ? List.of() : events.stream().map(WorkshopEventVO::toDTO).toList(),
				control == null ? null : control.toDTO(),
				buttons == null ? List.of() : buttons.stream().map(WorkshopButtonVO::toDTO).toList(),
				analysis == null ? null : analysis.toDTO(), selection, resultVariable);
	}

	/**
	 * 拒绝未声明的额外配置。
	 * @param key 未知字段
	 * @param value 传入值
	 */
	@JsonAnySetter
	void rejectUnknownField(String key, Object value) {
		throw new IllegalArgumentException("应用配置包含未声明的字段");
	}

}
