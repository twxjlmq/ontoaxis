package io.ontoaxis.aip.vo;

import io.ontoaxis.aip.dto.AgentDefinitionDTO;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import java.util.List;

/**
 * 助手配置。
 *
 * @param name 名称
 * @param description 说明
 * @param avatar 头像符号
 * @param instructions 系统指令
 * @param placeholder 输入提示
 * @param temperature 温度
 * @param providerId 模型提供商标识
 * @param providerVersion 模型提供商版本
 * @param model 模型标识
 * @param starters 起始问题
 * @param references 知识引用
 * @param variables 应用状态变量
 * @param tools 允许的工具
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "助手配置")
public record AgentDefinitionVO(
		@NotBlank @Size(max = 128) @Schema(description = "名称", requiredMode = Schema.RequiredMode.REQUIRED) String name,
		@NotNull @Size(max = 1000) @Schema(description = "说明",
				requiredMode = Schema.RequiredMode.REQUIRED) String description,
		@NotNull @Size(max = 32) @Schema(description = "头像符号",
				requiredMode = Schema.RequiredMode.REQUIRED) String avatar,
		@NotNull @Size(max = 12000) @Schema(description = "系统指令",
				requiredMode = Schema.RequiredMode.REQUIRED) String instructions,
		@NotNull @Size(max = 300) @Schema(description = "输入提示",
				requiredMode = Schema.RequiredMode.REQUIRED) String placeholder,
		@NotNull @DecimalMin("0") @DecimalMax("1") @Schema(description = "温度",
				requiredMode = Schema.RequiredMode.REQUIRED) Double temperature,
		@NotNull @Pattern(regexp = "(?:[0-9a-fA-F]{8}(?:-[0-9a-fA-F]{4}){3}-[0-9a-fA-F]{12})?") @Schema(
				description = "模型提供商标识", requiredMode = Schema.RequiredMode.REQUIRED) String providerId,
		@NotNull @PositiveOrZero @Schema(description = "模型提供商版本",
				requiredMode = Schema.RequiredMode.REQUIRED) Long providerVersion,
		@NotNull @Size(max = 128) @Schema(description = "模型标识",
				requiredMode = Schema.RequiredMode.REQUIRED) String model,
		@NotNull @Size(max = 10) @Schema(description = "起始问题",
				requiredMode = Schema.RequiredMode.REQUIRED) List<@NotBlank @Size(max = 500) String> starters,
		@NotNull @Size(max = 3) @Schema(description = "知识引用",
				requiredMode = Schema.RequiredMode.REQUIRED) List<@NotNull @Valid ChatReferenceVO> references,
		@NotNull @Size(max = 20) @Schema(description = "应用状态变量",
				requiredMode = Schema.RequiredMode.REQUIRED) List<@NotNull @Valid AgentVariableVO> variables,
		@NotNull @Size(max = 20) @Schema(description = "允许的工具",
				requiredMode = Schema.RequiredMode.REQUIRED) List<@NotNull @Valid AgentToolVO> tools) {
	/**
	 * @return 经过请求边界校验的助手配置
	 */
	public AgentDefinitionDTO toDTO() {
		return new AgentDefinitionDTO(name, description, avatar, instructions, placeholder, temperature, providerId,
				providerVersion, model, starters, references.stream().map(ChatReferenceVO::toDTO).toList(),
				variables.stream().map(AgentVariableVO::toDTO).toList(),
				tools.stream().map(AgentToolVO::toDTO).toList());
	}

	/**
	 * @param item 助手配置
	 * @return 接口视图
	 */
	public static AgentDefinitionVO from(AgentDefinitionDTO item) {
		return new AgentDefinitionVO(item.name(), item.description(), item.avatar(), item.instructions(),
				item.placeholder(), item.temperature(), item.providerId(), item.providerVersion(), item.model(),
				item.starters(), item.references().stream().map(r -> new ChatReferenceVO(r.id(), r.release())).toList(),
				item.variables().stream().map(AgentVariableVO::from).toList(),
				item.tools().stream().map(AgentToolVO::from).toList());
	}

	@Override
	public String toString() {
		return "AgentDefinitionVO[redacted]";
	}
}
