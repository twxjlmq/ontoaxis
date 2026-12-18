package io.ontoaxis.object.vo;

import com.fasterxml.jackson.annotation.JsonAnySetter;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

/**
 * 关联实例同步参数。
 *
 * @param version 固定的关联类型版本
 * @param runId 本次幂等请求号
 * @param preview 仅比较差异
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "关联实例同步参数")
public record LinkSyncRequestVO(
		@NotNull @Positive @Schema(description = "固定的关联类型版本", requiredMode = Schema.RequiredMode.REQUIRED) Long version,
		@NotBlank @Size(max = 36) @Schema(description = "本次幂等请求号",
				requiredMode = Schema.RequiredMode.REQUIRED) String runId,
		@NotNull @Schema(description = "仅比较差异", requiredMode = Schema.RequiredMode.REQUIRED) Boolean preview) {

	/**
	 * 拒绝客户端附加归属或未声明的字段。
	 * @param key 未知字段
	 * @param value 未知字段值
	 */
	@JsonAnySetter
	void rejectUnknownField(String key, Object value) {
		throw new IllegalArgumentException("关联请求包含未声明的字段");
	}
}
