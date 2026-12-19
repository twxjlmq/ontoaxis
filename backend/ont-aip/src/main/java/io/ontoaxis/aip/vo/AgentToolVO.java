package io.ontoaxis.aip.vo;

import io.ontoaxis.aip.dto.AgentToolDTO;
import io.ontoaxis.aip.enums.AgentToolKind;
import io.ontoaxis.core.validation.EnumValue;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

/**
 * 允许调用的助手工具。
 *
 * @param kind 工具类型
 * @param name 工具名
 * @param description 使用说明
 * @param refId 资源标识
 * @param version 资源版本，未选择时为零
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "允许调用的助手工具")
public record AgentToolVO(
		@NotNull @EnumValue(enumClass = AgentToolKind.class) @Schema(implementation = AgentToolKind.class,
				description = "工具类型", requiredMode = Schema.RequiredMode.REQUIRED) String kind,
		@NotBlank @Size(max = 64) @Schema(description = "工具名", requiredMode = Schema.RequiredMode.REQUIRED) String name,
		@NotNull @Size(max = 500) @Schema(description = "使用说明",
				requiredMode = Schema.RequiredMode.REQUIRED) String description,
		@NotNull @Pattern(regexp = "(?:[0-9a-fA-F]{8}(?:-[0-9a-fA-F]{4}){3}-[0-9a-fA-F]{12})?") @Schema(
				description = "资源标识", requiredMode = Schema.RequiredMode.REQUIRED) String refId,
		@NotNull @PositiveOrZero @Schema(description = "资源版本，未选择时为零",
				requiredMode = Schema.RequiredMode.REQUIRED) Long version) {
	/**
	 * @return 经过请求边界校验的允许调用的助手工具
	 */
	public AgentToolDTO toDTO() {
		return new AgentToolDTO(kind, name, description, refId, version);
	}

	/**
	 * @param item 允许调用的助手工具
	 * @return 接口视图
	 */
	public static AgentToolVO from(AgentToolDTO item) {
		return new AgentToolVO(item.kind(), item.name(), item.description(), item.refId(), item.version());
	}

	@Override
	public String toString() {
		return "AgentToolVO[redacted]";
	}
}
