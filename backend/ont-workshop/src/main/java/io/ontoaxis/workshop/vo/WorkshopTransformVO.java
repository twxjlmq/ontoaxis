package io.ontoaxis.workshop.vo;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import com.fasterxml.jackson.annotation.JsonAnySetter;
import io.ontoaxis.core.validation.EnumValue;
import io.ontoaxis.workshop.dto.WorkshopTransformDTO;
import io.ontoaxis.workshop.enums.WorkshopTransformKind;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 按引用计算的变量转换。
 *
 * @param kind 转换类型
 * @param left 输入变量标识
 * @param right 第二个输入变量标识，单输入转换为空
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "按引用计算的变量转换")
public record WorkshopTransformVO(
		@NotNull @EnumValue(enumClass = WorkshopTransformKind.class) @Schema(description = "转换类型",
				requiredMode = Schema.RequiredMode.REQUIRED, implementation = WorkshopTransformKind.class) String kind,
		@NotNull @Size(max = 64) @Schema(description = "输入变量标识",
				requiredMode = Schema.RequiredMode.REQUIRED) String left,
		@NotNull @Size(max = 64) @Schema(description = "第二个输入变量标识，单输入转换为空",
				requiredMode = Schema.RequiredMode.REQUIRED) String right) {

	/**
	 * @param item 按引用计算的变量转换快照
	 * @return 接口展示值
	 */
	public static WorkshopTransformVO from(WorkshopTransformDTO item) {
		return new WorkshopTransformVO(item.kind(), item.left(), item.right());
	}

	/**
	 * @return 校验后交给应用服务的按引用计算的变量转换
	 */
	public WorkshopTransformDTO toDTO() {
		return new WorkshopTransformDTO(kind, left, right);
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
