package io.ontoaxis.logic.vo;

import java.util.Map;
import com.fasterxml.jackson.annotation.JsonAnySetter;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.Positive;

/**
 * 草稿试算请求。
 *
 * @param version 当前草稿版本
 * @param definition 编辑器中待验证的草稿
 * @param inputs 输入名称与类型化文本值
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "草稿试算请求")
public record LogicPreviewVO(
		@Schema(description = "当前草稿版本", requiredMode = Schema.RequiredMode.REQUIRED) @Positive long version,
		@Schema(description = "编辑器中待验证的草稿",
				requiredMode = Schema.RequiredMode.REQUIRED) @Valid @NotNull LogicDefinitionVO definition,
		@Schema(description = "输入名称与类型化文本值", requiredMode = Schema.RequiredMode.REQUIRED) @NotNull @Size(
				max = 24) Map<@NotBlank @Size(max = 64) String, @NotNull @Size(max = 8192) String> inputs) {

	/**
	 * @param key 未声明的请求字段
	 * @param value 拒绝外部指定执行身份、策略或调用来源
	 */
	@JsonAnySetter
	void rejectUnknownField(String key, Object value) {
		throw new IllegalArgumentException("函数请求包含未声明的字段");
	}
}
