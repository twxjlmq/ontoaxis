package io.ontoaxis.workshop.vo;

import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import com.fasterxml.jackson.annotation.JsonAnySetter;
import com.fasterxml.jackson.annotation.JsonInclude;
import io.ontoaxis.workshop.dto.WorkshopSectionDTO;
import io.swagger.v3.oas.annotations.media.Schema;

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
@Schema(description = "页面分区")
public record WorkshopSectionVO(
		@NotNull @Pattern(regexp = "[A-Za-z][A-Za-z0-9_-]{0,63}") @Schema(description = "分区标识",
				requiredMode = Schema.RequiredMode.REQUIRED) String id,
		@NotBlank @Size(max = 100) @Schema(description = "分区名称",
				requiredMode = Schema.RequiredMode.REQUIRED) String name,
		@NotNull @Min(1) @Max(4) @Schema(description = "布局列数，1 至 4",
				requiredMode = Schema.RequiredMode.REQUIRED) Integer columns,
		@NotNull @Size(max = 100) @Schema(description = "按顺序排列的组件",
				requiredMode = Schema.RequiredMode.REQUIRED) List<@NotNull @Valid WorkshopWidgetVO> widgets,
		@JsonInclude(JsonInclude.Include.NON_NULL) @Valid @Schema(description = "分区布局，省略使用普通分区",
				requiredMode = Schema.RequiredMode.NOT_REQUIRED) WorkshopLayoutVO layout) {

	/**
	 * @param item 页面分区快照
	 * @return 接口展示值
	 */
	public static WorkshopSectionVO from(WorkshopSectionDTO item) {
		return new WorkshopSectionVO(item.id(), item.name(), item.columns(),
				item.widgets().stream().map(WorkshopWidgetVO::from).toList(),
				item.layout() == null ? null : WorkshopLayoutVO.from(item.layout()));
	}

	/**
	 * @return 校验后交给应用服务的页面分区
	 */
	public WorkshopSectionDTO toDTO() {
		return new WorkshopSectionDTO(id, name, columns, widgets.stream().map(WorkshopWidgetVO::toDTO).toList(),
				layout == null ? null : layout.toDTO());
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
