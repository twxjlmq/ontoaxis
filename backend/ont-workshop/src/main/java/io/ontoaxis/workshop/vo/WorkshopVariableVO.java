package io.ontoaxis.workshop.vo;

import java.util.List;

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
 * @param value 标量初始值，集合和数组为空
 * @param transform 变量转换，省略使用静态值或基础对象集合
 * @param values 字符串数组初始选项，省略为空数组
 * @param savedSetId 已保存的基础对象集合标识
 * @param savedSetVersion 固定的集合版本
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
		@NotNull @Size(max = 8192) @Schema(description = "标量初始值，集合和数组为空",
				requiredMode = Schema.RequiredMode.REQUIRED) String value,
		@JsonInclude(JsonInclude.Include.NON_NULL) @Valid @Schema(description = "变量转换，省略使用静态值或基础对象集合",
				requiredMode = Schema.RequiredMode.NOT_REQUIRED) WorkshopTransformVO transform,
		@JsonInclude(JsonInclude.Include.NON_NULL) @Size(max = 100) @Schema(description = "字符串数组初始选项，省略为空数组",
				requiredMode = Schema.RequiredMode.NOT_REQUIRED) List<@NotBlank @Size(max = 256) String> values,
		@JsonInclude(JsonInclude.Include.NON_EMPTY) @Size(max = 36) @Schema(description = "已保存的基础集合",
				requiredMode = Schema.RequiredMode.NOT_REQUIRED) String savedSetId,
		@JsonInclude(JsonInclude.Include.NON_NULL) @jakarta.validation.constraints.Positive @Schema(
				description = "固定的集合版本", requiredMode = Schema.RequiredMode.NOT_REQUIRED) Long savedSetVersion) {

	/**
	 * @param item 应用变量快照
	 * @return 接口展示值
	 */
	public static WorkshopVariableVO from(WorkshopVariableDTO item) {
		return new WorkshopVariableVO(item.id(), item.name(), item.kind(), item.typeId(), item.value(),
				item.transform() == null ? null : WorkshopTransformVO.from(item.transform()), item.values(),
				item.savedSetId(), item.savedSetVersion());
	}

	/**
	 * @return 校验后交给应用服务的应用变量
	 */
	public WorkshopVariableDTO toDTO() {
		return new WorkshopVariableDTO(id, name, kind, typeId, value, transform == null ? null : transform.toDTO(),
				values, savedSetId, savedSetVersion);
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
