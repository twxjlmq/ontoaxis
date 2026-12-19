package io.ontoaxis.core.vo;

import io.ontoaxis.core.dto.ComponentOriginDTO;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

/**
 * 运行页声明的组件位置，由应用模块按当前发布快照验证。
 *
 * @param appId 应用标识
 * @param release 应用发布序号
 * @param widgetId 组件标识
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "已发布应用中的调用组件，独立调用时省略")
public record ComponentOriginVO(
		@NotBlank @Size(max = 36) @Schema(description = "应用标识",
				requiredMode = Schema.RequiredMode.REQUIRED) String appId,
		@Positive @Schema(description = "应用发布序号", requiredMode = Schema.RequiredMode.REQUIRED) long release,
		@NotNull @Pattern(regexp = "[A-Za-z][A-Za-z0-9_-]{0,63}") @Schema(description = "组件标识",
				requiredMode = Schema.RequiredMode.REQUIRED) String widgetId) {

	/**
	 * @param source 可选的调用位置
	 * @return 独立调用返回空，嵌入调用返回待核验的位置
	 */
	public static ComponentOriginDTO from(ComponentOriginVO source) {
		return source == null ? null : new ComponentOriginDTO(source.appId(), source.release(), source.widgetId());
	}
}
