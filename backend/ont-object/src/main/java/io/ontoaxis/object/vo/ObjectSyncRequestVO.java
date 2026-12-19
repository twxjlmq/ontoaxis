package io.ontoaxis.object.vo;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import com.fasterxml.jackson.annotation.JsonAnySetter;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 请求一次全量或增量同步。调用方重发原请求使用相同标识，重新读取则分配新标识。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "对象同步执行参数")
public record ObjectSyncRequestVO(
		@Positive @Schema(description = "当前类型版本", requiredMode = Schema.RequiredMode.REQUIRED) long release,
		@NotBlank @Size(max = 36) @Schema(description = "运行 UUID",
				requiredMode = Schema.RequiredMode.REQUIRED) String runId,
		@NotNull @Schema(description = "仅预览差异，实际同步将重新读取", requiredMode = Schema.RequiredMode.REQUIRED) Boolean preview,
		@NotNull @Size(max = 36) @Schema(description = "重试来源 UUID，首次为空串",
				requiredMode = Schema.RequiredMode.REQUIRED) String retryOf,
		@Size(max = 255) @Schema(description = "单调递增的整数列，留空执行全量同步",
				requiredMode = Schema.RequiredMode.NOT_REQUIRED) String cursorField) {

	/**
	 * 拒绝外部指派运行主体或篡改取数范围。
	 * @param key 未知字段名
	 * @param value 忽略的字段值
	 * @throws IllegalArgumentException 请求包含未声明字段
	 */
	@JsonAnySetter
	void rejectUnknownField(String key, Object value) {
		throw new IllegalArgumentException("同步参数含有不支持的字段");
	}

}
