package io.ontoaxis.automation.vo;

import java.util.List;
import java.util.Map;
import io.ontoaxis.automation.dto.AutomationStepDTO;
import io.ontoaxis.automation.enums.AutomationStepKind;
import io.ontoaxis.core.validation.EnumValue;
import io.swagger.v3.oas.annotations.media.Schema;
import com.fasterxml.jackson.annotation.JsonAnySetter;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

/**
 * 可编排效果。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "可编排效果")
public record AutomationStepVO(
		@NotNull @Pattern(regexp = "[A-Za-z][A-Za-z0-9_]{0,63}") @Schema(description = "稳定步骤编码",
				requiredMode = Schema.RequiredMode.REQUIRED) String key,
		@NotBlank @Size(max = 100) @Schema(description = "步骤名称",
				requiredMode = Schema.RequiredMode.REQUIRED) String name,
		@NotBlank @EnumValue(enumClass = AutomationStepKind.class) @Schema(implementation = AutomationStepKind.class,
				description = "效果种类", requiredMode = Schema.RequiredMode.REQUIRED) String kind,
		@NotNull @Size(max = 36) @Schema(description = "函数或动作标识",
				requiredMode = Schema.RequiredMode.REQUIRED) String refId,
		@Min(0) @Schema(description = "引用版本", requiredMode = Schema.RequiredMode.REQUIRED) long version,
		@NotNull @Size(max = 64) @Schema(description = "参数来源",
				requiredMode = Schema.RequiredMode.REQUIRED) Map<@NotBlank @Size(max = 128) String, @NotNull @Size(
						max = 8192) String> bindings,
		@Schema(description = "仅返回真才继续", requiredMode = Schema.RequiredMode.REQUIRED) boolean requireTrue,
		@NotNull @Size(max = 300) @Schema(description = "站内通知正文",
				requiredMode = Schema.RequiredMode.REQUIRED) String text,
		@NotNull @Size(max = 10) @Schema(description = "逐级审批人",
				requiredMode = Schema.RequiredMode.REQUIRED) List<@NotBlank @Size(max = 255) String> reviewers,
		@NotNull @Size(max = 64) @Schema(description = "分支引用的前序函数编码",
				requiredMode = Schema.RequiredMode.REQUIRED) String condition,
		@NotNull @Size(max = 8192) @Schema(description = "分支匹配值",
				requiredMode = Schema.RequiredMode.REQUIRED) String expected,
		@Schema(description = "已确认无人值守外发的助手版本和参数来源") Boolean agentConfirmed) {
	/**
	 * @return 可编排效果
	 */
	public static AutomationStepVO from(AutomationStepDTO item) {
		return new AutomationStepVO(item.key(), item.name(), item.kind(), item.refId(), item.version(), item.bindings(),
				item.requireTrue(), item.text(), item.reviewers(), item.condition(), item.expected(),
				item.agentConfirmed());
	}

	/**
	 * @return 可编排效果的服务参数
	 */
	public AutomationStepDTO toDTO() {
		return new AutomationStepDTO(key, name, kind, refId, version, bindings, requireTrue, text, reviewers, condition,
				expected, Boolean.TRUE.equals(agentConfirmed));
	}

	/** 防止客户端指定步骤完成状态等内部字段。 */
	@JsonAnySetter
	void rejectUnknownField(String key, Object value) {
		throw new IllegalArgumentException("自动化配置包含未声明的字段");
	}
}
