package io.ontoaxis.workshop.vo;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import com.fasterxml.jackson.annotation.JsonAnySetter;
import com.fasterxml.jackson.annotation.JsonInclude;
import io.ontoaxis.core.validation.EnumValue;
import io.ontoaxis.workshop.dto.WorkshopVariableDTO;
import io.ontoaxis.workshop.enums.WorkshopVariableKind;
import io.swagger.v3.oas.annotations.media.Schema;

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
@Schema(description = "应用变量")
public record WorkshopVariableVO(
		@NotNull @Pattern(regexp = "[A-Za-z][A-Za-z0-9_-]{0,63}") @Schema(description = "变量标识",
				requiredMode = Schema.RequiredMode.REQUIRED) String id,
		@NotBlank @Size(max = 100) @Schema(description = "变量名称",
				requiredMode = Schema.RequiredMode.REQUIRED) String name,
		@NotNull @EnumValue(enumClass = WorkshopVariableKind.class) @Schema(description = "变量类型",
				requiredMode = Schema.RequiredMode.REQUIRED, implementation = WorkshopVariableKind.class) String kind,
		@NotNull @Pattern(regexp = "(?:[0-9a-fA-F]{8}(?:-[0-9a-fA-F]{4}){3}-[0-9a-fA-F]{12})?") @Schema(
				description = "对象集合的对象类型标识，标量为空", requiredMode = Schema.RequiredMode.REQUIRED) String typeId,
		@NotNull @Size(max = 8192) @Schema(description = "标量初始值，集合为空",
				requiredMode = Schema.RequiredMode.REQUIRED) String value,
		@JsonInclude(JsonInclude.Include.NON_NULL) @Valid @Schema(description = "变量转换，省略使用静态值或基础对象集合",
				requiredMode = Schema.RequiredMode.NOT_REQUIRED) WorkshopTransformVO transform) {

	/**
	 * @param item 应用变量快照
	 * @return 接口展示值
	 */
	public static WorkshopVariableVO from(WorkshopVariableDTO item) {
		return new WorkshopVariableVO(item.id(), item.name(), item.kind(), item.typeId(), item.value(),
				item.transform() == null ? null : WorkshopTransformVO.from(item.transform()));
	}

	/**
	 * @return 校验后交给应用服务的应用变量
	 */
	public WorkshopVariableDTO toDTO() {
		return new WorkshopVariableDTO(id, name, kind, typeId, value, transform == null ? null : transform.toDTO());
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
