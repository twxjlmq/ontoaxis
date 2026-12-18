package io.ontoaxis.workshop.vo;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import com.fasterxml.jackson.annotation.JsonAnySetter;
import io.ontoaxis.core.validation.EnumValue;
import io.ontoaxis.workshop.dto.WorkshopLayoutDTO;
import io.ontoaxis.workshop.enums.WorkshopDrawerSide;
import io.ontoaxis.workshop.enums.WorkshopLayoutMode;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 分区布局。
 *
 * @param parent 同页父分区标识，根分区为空
 * @param mode 展示方式
 * @param width 宽度，0 自适应或 120 至 1600 像素
 * @param height 高度，0 自适应或 120 至 1600 像素
 * @param side 抽屉所在侧
 * @param collapsible 允许折叠
 * @param collapsed 初始折叠状态
 * @param visibleWhen 可见条件的布尔变量标识，无条件为空
 * @param stateVariable 控制折叠或浮层打开状态的可写布尔变量标识，未绑定为空
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "分区布局")
public record WorkshopLayoutVO(
		@NotNull @Size(max = 64) @Schema(description = "同页父分区标识，根分区为空",
				requiredMode = Schema.RequiredMode.REQUIRED) String parent,
		@NotNull @EnumValue(enumClass = WorkshopLayoutMode.class) @Schema(description = "展示方式",
				requiredMode = Schema.RequiredMode.REQUIRED, implementation = WorkshopLayoutMode.class) String mode,
		@NotNull @Min(0) @Max(1600) @Schema(description = "宽度，0 自适应或 120 至 1600 像素",
				requiredMode = Schema.RequiredMode.REQUIRED) Integer width,
		@NotNull @Min(0) @Max(1600) @Schema(description = "高度，0 自适应或 120 至 1600 像素",
				requiredMode = Schema.RequiredMode.REQUIRED) Integer height,
		@NotNull @EnumValue(enumClass = WorkshopDrawerSide.class) @Schema(description = "抽屉所在侧",
				requiredMode = Schema.RequiredMode.REQUIRED, implementation = WorkshopDrawerSide.class) String side,
		@NotNull @Schema(description = "允许折叠", requiredMode = Schema.RequiredMode.REQUIRED) Boolean collapsible,
		@NotNull @Schema(description = "初始折叠状态", requiredMode = Schema.RequiredMode.REQUIRED) Boolean collapsed,
		@NotNull @Size(max = 64) @Schema(description = "可见条件的布尔变量标识，无条件为空",
				requiredMode = Schema.RequiredMode.REQUIRED) String visibleWhen,
		@NotNull @Size(max = 64) @Schema(description = "控制折叠或浮层打开状态的可写布尔变量标识，未绑定为空",
				requiredMode = Schema.RequiredMode.REQUIRED) String stateVariable) {

	/**
	 * @param item 分区布局快照
	 * @return 接口展示值
	 */
	public static WorkshopLayoutVO from(WorkshopLayoutDTO item) {
		return new WorkshopLayoutVO(item.parent(), item.mode(), item.width(), item.height(), item.side(),
				item.collapsible(), item.collapsed(), item.visibleWhen(), item.stateVariable());
	}

	/**
	 * @return 校验后交给应用服务的分区布局
	 */
	public WorkshopLayoutDTO toDTO() {
		return new WorkshopLayoutDTO(parent, mode, width, height, side, collapsible, collapsed, visibleWhen,
				stateVariable);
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
