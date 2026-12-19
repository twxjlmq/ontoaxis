package io.ontoaxis.object.vo;

import com.fasterxml.jackson.annotation.JsonAnySetter;
import io.ontoaxis.object.dto.ActionRequestDTO;
import io.ontoaxis.core.vo.ComponentOriginVO;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import java.util.Map;

/**
 * 动作参数及预期版本。
 *
 * @param requestId 请求 UUID，重试时保持不变
 * @param version 动作版本
 * @param objectId 来源对象标识，不适用时为空串
 * @param objectVersion 对应预期版本，不适用时为零
 * @param targetId 目标对象标识，不适用时为空串
 * @param targetVersion 对应预期版本，不适用时为零
 * @param linkId 待解除关联标识，不适用时为空串
 * @param linkVersion 对应预期版本，不适用时为零
 * @param values 调用方填写的参数值
 * @param origin 应用运行页调用组件位置，可省略
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "动作参数及预期版本")
public record ActionRequestVO(
		@NotBlank @Size(max = 36) @Schema(description = "请求 UUID，重试时保持不变",
				requiredMode = Schema.RequiredMode.REQUIRED) String requestId,
		@Positive @Schema(description = "动作版本", requiredMode = Schema.RequiredMode.REQUIRED) long version,
		@NotNull @Size(max = 36) @Schema(description = "来源对象标识，不适用时为空串",
				requiredMode = Schema.RequiredMode.REQUIRED) String objectId,
		@PositiveOrZero @Schema(description = "对应预期版本，不适用时为零",
				requiredMode = Schema.RequiredMode.REQUIRED) long objectVersion,
		@NotNull @Size(max = 36) @Schema(description = "目标对象标识，不适用时为空串",
				requiredMode = Schema.RequiredMode.REQUIRED) String targetId,
		@PositiveOrZero @Schema(description = "对应预期版本，不适用时为零",
				requiredMode = Schema.RequiredMode.REQUIRED) long targetVersion,
		@NotNull @Size(max = 36) @Schema(description = "待解除关联标识，不适用时为空串",
				requiredMode = Schema.RequiredMode.REQUIRED) String linkId,
		@PositiveOrZero @Schema(description = "对应预期版本，不适用时为零",
				requiredMode = Schema.RequiredMode.REQUIRED) long linkVersion,
		@NotNull @Size(max = 100) @Schema(description = "调用方填写的参数值",
				requiredMode = Schema.RequiredMode.REQUIRED) Map<@NotBlank @Size(max = 64) String, @NotNull @Size(
						max = 4000) String> values,
		@Valid @Schema(description = "应用运行页调用组件位置") ComponentOriginVO origin) {

	/**
	 * @return 动作服务使用的输入
	 */
	public ActionRequestDTO toDTO() {
		return new ActionRequestDTO(requestId, version, objectId, objectVersion, targetId, targetVersion, linkId,
				linkVersion, values);
	}

	/**
	 * 拒绝附加身份、审批结论等未声明字段。
	 * @param key 未声明字段
	 * @param value 字段值
	 */
	@JsonAnySetter
	void rejectUnknownField(String key, Object value) {
		throw new IllegalArgumentException("动作请求包含未声明的字段");
	}
}
