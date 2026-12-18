package io.ontoaxis.logic.vo;

import com.fasterxml.jackson.annotation.JsonAnySetter;
import io.ontoaxis.core.validation.EnumValue;
import io.ontoaxis.logic.dto.LogicDefinitionDTO;
import io.ontoaxis.logic.enums.LogicValueType;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.List;

/**
 * 函数定义。
 *
 * @param code 函数 API 名称
 * @param name 显示名称
 * @param description 函数说明
 * @param inputs 输入参数
 * @param blocks 有序计算块
 * @param outputType 返回类型
 * @param tests 测试用例
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "函数定义")
public record LogicDefinitionVO(
		@NotBlank @Pattern(regexp = "[A-Za-z][A-Za-z0-9_]{0,63}") @Schema(description = "函数 API 名称",
				requiredMode = Schema.RequiredMode.REQUIRED) String code,
		@NotBlank @Size(max = 100) @Schema(description = "显示名称",
				requiredMode = Schema.RequiredMode.REQUIRED) String name,
		@NotNull @Size(max = 1000) @Schema(description = "函数说明",
				requiredMode = Schema.RequiredMode.REQUIRED) String description,
		@NotNull @Size(max = 24) @Schema(description = "输入参数",
				requiredMode = Schema.RequiredMode.REQUIRED) List<@Valid @NotNull LogicInputVO> inputs,
		@NotNull @Size(max = 40) @Schema(description = "有序计算块",
				requiredMode = Schema.RequiredMode.REQUIRED) List<@Valid @NotNull LogicBlockVO> blocks,
		@NotNull @EnumValue(enumClass = LogicValueType.class) @Schema(description = "返回类型",
				requiredMode = Schema.RequiredMode.REQUIRED, implementation = LogicValueType.class) String outputType,
		@NotNull @Size(max = 20) @Schema(description = "测试用例",
				requiredMode = Schema.RequiredMode.REQUIRED) List<@Valid @NotNull LogicTestVO> tests) {

	/**
	 * @param source 函数服务返回的数据
	 * @return 函数定义视图
	 */
	public static LogicDefinitionVO from(LogicDefinitionDTO source) {
		return new LogicDefinitionVO(source.code(), source.name(), source.description(),
				source.inputs().stream().map(LogicInputVO::from).toList(),
				source.blocks().stream().map(LogicBlockVO::from).toList(), source.outputType(),
				source.tests().stream().map(LogicTestVO::from).toList());
	}

	/**
	 * @return 函数服务使用的函数定义
	 */
	public LogicDefinitionDTO toDTO() {
		return new LogicDefinitionDTO(this.code, this.name, this.description,
				this.inputs.stream().map(LogicInputVO::toDTO).toList(),
				this.blocks.stream().map(LogicBlockVO::toDTO).toList(), this.outputType,
				this.tests.stream().map(LogicTestVO::toDTO).toList());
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
