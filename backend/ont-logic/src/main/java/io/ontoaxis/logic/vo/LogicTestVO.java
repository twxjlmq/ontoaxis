package io.ontoaxis.logic.vo;

import com.fasterxml.jackson.annotation.JsonAnySetter;
import io.ontoaxis.logic.dto.LogicTestDTO;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.Map;

/**
 * 函数测试用例。
 *
 * @param name 用例名称
 * @param inputs 输入名称和测试值
 * @param expected 期望结果
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "函数测试用例")
public record LogicTestVO(
		@NotBlank @Size(max = 100) @Schema(description = "用例名称",
				requiredMode = Schema.RequiredMode.REQUIRED) String name,
		@NotNull @Size(max = 24) @Schema(description = "输入名称和测试值",
				requiredMode = Schema.RequiredMode.REQUIRED) Map<@NotBlank @Pattern(
						regexp = "[A-Za-z][A-Za-z0-9_]{0,63}") String, @NotNull @Size(max = 8192) String> inputs,
		@NotNull @Size(max = 8192) @Schema(description = "期望结果",
				requiredMode = Schema.RequiredMode.REQUIRED) String expected) {

	/**
	 * @param source 函数服务返回的数据
	 * @return 函数测试用例视图
	 */
	public static LogicTestVO from(LogicTestDTO source) {
		return new LogicTestVO(source.name(), source.inputs(), source.expected());
	}

	/**
	 * @return 函数服务使用的函数测试用例
	 */
	public LogicTestDTO toDTO() {
		return new LogicTestDTO(this.name, this.inputs, this.expected);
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
