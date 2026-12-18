package io.ontoaxis.workshop.vo;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import com.fasterxml.jackson.annotation.JsonAnySetter;
import io.ontoaxis.core.validation.EnumValue;
import io.ontoaxis.workshop.dto.WorkshopEventDTO;
import io.ontoaxis.workshop.enums.WorkshopEventKind;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 按组件内顺序执行的界面事件。
 *
 * @param kind 事件类型
 * @param target 目标变量、页面或分区标识
 * @param source 赋值来源变量标识，其他事件为空
 * @param when 执行条件的布尔变量标识，无条件为空
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "按组件内顺序执行的界面事件")
public record WorkshopEventVO(
		@NotNull @EnumValue(enumClass = WorkshopEventKind.class) @Schema(description = "事件类型",
				requiredMode = Schema.RequiredMode.REQUIRED, implementation = WorkshopEventKind.class) String kind,
		@NotNull @Size(max = 64) @Schema(description = "目标变量、页面或分区标识",
				requiredMode = Schema.RequiredMode.REQUIRED) String target,
		@NotNull @Size(max = 64) @Schema(description = "赋值来源变量标识，其他事件为空",
				requiredMode = Schema.RequiredMode.REQUIRED) String source,
		@NotNull @Size(max = 64) @Schema(description = "执行条件的布尔变量标识，无条件为空",
				requiredMode = Schema.RequiredMode.REQUIRED) String when) {

	/**
	 * @param item 按组件内顺序执行的界面事件快照
	 * @return 接口展示值
	 */
	public static WorkshopEventVO from(WorkshopEventDTO item) {
		return new WorkshopEventVO(item.kind(), item.target(), item.source(), item.when());
	}

	/**
	 * @return 校验后交给应用服务的按组件内顺序执行的界面事件
	 */
	public WorkshopEventDTO toDTO() {
		return new WorkshopEventDTO(kind, target, source, when);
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
