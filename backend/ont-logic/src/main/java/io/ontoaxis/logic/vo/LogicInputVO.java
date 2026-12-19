package io.ontoaxis.logic.vo;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import com.fasterxml.jackson.annotation.JsonAnySetter;
import com.fasterxml.jackson.annotation.JsonInclude;
import io.ontoaxis.core.validation.EnumValue;
import io.ontoaxis.logic.dto.LogicInputDTO;
import io.ontoaxis.logic.enums.LogicInputType;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 函数输入。
 *
 * @param name 输入名称
 * @param type 输入类型
 * @param description 输入说明
 * @param typeId 对象集合的已发布类型标识，普通参数省略
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "函数输入")
public record LogicInputVO(
		@NotBlank @Pattern(regexp = "[A-Za-z][A-Za-z0-9_]{0,63}") @Schema(description = "输入名称",
				requiredMode = Schema.RequiredMode.REQUIRED) String name,
		@NotNull @EnumValue(enumClass = LogicInputType.class) @Schema(description = "输入类型",
				requiredMode = Schema.RequiredMode.REQUIRED, implementation = LogicInputType.class) String type,
		@NotNull @Size(max = 1000) @Schema(description = "输入说明",
				requiredMode = Schema.RequiredMode.REQUIRED) String description,
		@JsonInclude(JsonInclude.Include.NON_NULL) @Size(max = 64) @Schema(description = "对象集合的已发布类型标识，其他类型省略",
				requiredMode = Schema.RequiredMode.NOT_REQUIRED) String typeId) {

	/**
	 * @param source 函数服务返回的数据
	 * @return 函数输入视图
	 */
	public static LogicInputVO from(LogicInputDTO source) {
		return new LogicInputVO(source.name(), source.type(), source.description(), source.typeId());
	}

	/**
	 * @return 函数服务使用的函数输入
	 */
	public LogicInputDTO toDTO() {
		return new LogicInputDTO(this.name, this.type, this.description, this.typeId);
	}

	/**
	 * 拒绝未声明字段，避免调用方误传身份或执行选项。
	 * @param key 字段名
	 * @param value 字段值
	 */
	@JsonAnySetter
	void rejectUnknownField(String key, Object value) {
		throw new IllegalArgumentException("函数请求包含未声明的字段");
	}

}
