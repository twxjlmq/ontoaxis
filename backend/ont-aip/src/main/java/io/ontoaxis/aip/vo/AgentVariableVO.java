package io.ontoaxis.aip.vo;

import io.ontoaxis.aip.dto.AgentVariableDTO;
import io.ontoaxis.aip.enums.AgentVariableKind;
import io.ontoaxis.core.validation.EnumValue;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

/**
 * 应用状态变量。
 *
 * @param name 变量名
 * @param description 变量说明
 * @param kind 变量类型
 * @param value 字符串初始值
 * @param visible 是否直接向模型提供变量值
 * @param objectTypeId 对象类型标识
 * @param setId 保存的集合标识
 * @param setVersion 固定集合版本，未选传零
 * @param outputFrom 自动回写的对象查询或集合上下文名称
 * @param citationFrom 点击单个引用时回写的来源名称
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "应用状态变量")
public record AgentVariableVO(
		@NotBlank @Size(max = 64) @Schema(description = "变量名", requiredMode = Schema.RequiredMode.REQUIRED) String name,
		@NotNull @Size(max = 500) @Schema(description = "变量说明",
				requiredMode = Schema.RequiredMode.REQUIRED) String description,
		@NotNull @EnumValue(enumClass = AgentVariableKind.class) @Schema(implementation = AgentVariableKind.class,
				description = "变量类型", requiredMode = Schema.RequiredMode.REQUIRED) String kind,
		@NotNull @Size(max = 2000) @Schema(description = "字符串初始值",
				requiredMode = Schema.RequiredMode.REQUIRED) String value,
		@NotNull @Schema(description = "是否直接向模型提供变量值", requiredMode = Schema.RequiredMode.REQUIRED) Boolean visible,
		@NotNull @Pattern(regexp = "(?:[0-9a-fA-F]{8}(?:-[0-9a-fA-F]{4}){3}-[0-9a-fA-F]{12})?") @Schema(
				description = "对象类型标识", requiredMode = Schema.RequiredMode.REQUIRED) String objectTypeId,
		@NotNull @Pattern(regexp = "(?:[0-9a-fA-F]{8}(?:-[0-9a-fA-F]{4}){3}-[0-9a-fA-F]{12})?") @Schema(
				description = "保存的集合标识", requiredMode = Schema.RequiredMode.REQUIRED) String setId,
		@NotNull @PositiveOrZero @Schema(description = "固定集合版本，未选传零",
				requiredMode = Schema.RequiredMode.REQUIRED) Long setVersion,
		@Size(max = 64) @Schema(description = "本轮完成后写入集合的对象工具或集合变量名称") String outputFrom,
		@Size(max = 64) @Schema(description = "点击对象引用时写入集合的工具或集合变量名称") String citationFrom) {
	/**
	 * @return 经过请求边界校验的应用状态变量
	 */
	public AgentVariableDTO toDTO() {
		return new AgentVariableDTO(name, description, kind, value, visible, objectTypeId, setId, setVersion,
				outputFrom, citationFrom);
	}

	/**
	 * @param item 应用状态变量
	 * @return 接口视图
	 */
	public static AgentVariableVO from(AgentVariableDTO item) {
		return new AgentVariableVO(item.name(), item.description(), item.kind(), item.value(), item.visible(),
				item.objectTypeId(), item.setId(), item.setVersion(), item.outputFrom(), item.citationFrom());
	}

	@Override
	public String toString() {
		return "AgentVariableVO[redacted]";
	}
}
