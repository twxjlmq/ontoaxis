package io.ontoaxis.logic.vo;

import com.fasterxml.jackson.annotation.JsonAnySetter;
import io.ontoaxis.core.validation.EnumValue;
import io.ontoaxis.logic.dto.LogicBlockDTO;
import io.ontoaxis.logic.enums.LogicOperator;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.List;

/**
 * 计算块。
 *
 * @param name 计算结果名称
 * @param operator 运算类型
 * @param arguments 有序参数
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "计算块")
public record LogicBlockVO(
		@NotBlank @Pattern(regexp = "[A-Za-z][A-Za-z0-9_]{0,63}") @Schema(description = "计算结果名称",
				requiredMode = Schema.RequiredMode.REQUIRED) String name,
		@NotNull @EnumValue(enumClass = LogicOperator.class) @Schema(description = "运算类型",
				requiredMode = Schema.RequiredMode.REQUIRED, implementation = LogicOperator.class) String operator,
		@NotNull @Size(max = 6) @Schema(description = "有序参数",
				requiredMode = Schema.RequiredMode.REQUIRED) List<@Valid @NotNull LogicArgumentVO> arguments) {

	/**
	 * @param source 函数服务返回的数据
	 * @return 计算块视图
	 */
	public static LogicBlockVO from(LogicBlockDTO source) {
		return new LogicBlockVO(source.name(), source.operator(),
				source.arguments().stream().map(LogicArgumentVO::from).toList());
	}

	/**
	 * @return 函数服务使用的计算块
	 */
	public LogicBlockDTO toDTO() {
		return new LogicBlockDTO(this.name, this.operator,
				this.arguments.stream().map(LogicArgumentVO::toDTO).toList());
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
