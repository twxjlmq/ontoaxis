package io.ontoaxis.logic.vo;

import com.fasterxml.jackson.annotation.JsonAnySetter;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

/**
 * 运行草稿测试。
 *
 * @param version 当前草稿版本
 * @param definition 编辑器中待验证的草稿
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "运行草稿测试")
public record LogicTestRequestVO(
		@Schema(description = "当前草稿版本", requiredMode = Schema.RequiredMode.REQUIRED) @Positive long version,
		@Schema(description = "编辑器中待验证的草稿",
				requiredMode = Schema.RequiredMode.REQUIRED) @Valid @NotNull LogicDefinitionVO definition) {

	/**
	 * @param key 未声明的请求字段
	 * @param value 拒绝外部指定执行身份、策略或调用来源
	 */
	@JsonAnySetter
	void rejectUnknownField(String key, Object value) {
		throw new IllegalArgumentException("函数请求包含未声明的字段");
	}
}
