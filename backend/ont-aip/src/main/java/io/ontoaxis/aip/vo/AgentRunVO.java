package io.ontoaxis.aip.vo;

import io.ontoaxis.aip.dto.AgentRunDTO;
import io.ontoaxis.core.vo.ComponentOriginVO;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.Map;

/**
 * 个人助手试用或正式问答
 *
 * @param requestId 本轮唯一标识
 * @param sessionId 对话标识
 * @param release 发布版本，零为试聊
 * @param definition 试用时的编辑内容
 * @param question 当前问题
 * @param history 确认外发的前文
 * @param variables 文本变量值
 * @param objectFields 各变量或对象工具获准外发的可见属性编码
 * @param confirmed 已核对模型和外发范围
 * @param keepHistory 本轮正式问答是否留存，默认关闭
 * @param nativeTools 使用模型原生工具协议
 * @param objectSets 当前会话的集合成员，缺省为初始值
 * @param origin 应用运行页调用组件位置，可省略
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "个人助手试用或正式问答")
public record AgentRunVO(
		@NotBlank @Size(max = 36) @Schema(description = "本轮唯一标识",
				requiredMode = Schema.RequiredMode.REQUIRED) String requestId,
		@NotBlank @Size(max = 36) @Schema(description = "对话标识",
				requiredMode = Schema.RequiredMode.REQUIRED) String sessionId,
		@NotNull @PositiveOrZero @Schema(description = "发布版本，零为试聊",
				requiredMode = Schema.RequiredMode.REQUIRED) Long release,
		@Valid @Schema(description = "试用时的编辑内容") AgentDefinitionVO definition,
		@NotBlank @Size(max = 2000) @Schema(description = "当前问题",
				requiredMode = Schema.RequiredMode.REQUIRED) String question,
		@NotNull @Size(max = 3) @Valid @Schema(description = "确认外发的前文",
				requiredMode = Schema.RequiredMode.REQUIRED) List<@NotNull AgentHistoryVO> history,
		@NotNull @Size(max = 24) @Schema(description = "文本变量值",
				requiredMode = Schema.RequiredMode.REQUIRED) Map<@Size(max = 64) String, @NotNull @Size(
						max = 2000) String> variables,
		@NotNull @Schema(description = "已核对模型和外发范围", requiredMode = Schema.RequiredMode.REQUIRED) Boolean confirmed,
		@NotNull @Schema(description = "使用模型原生工具协议", requiredMode = Schema.RequiredMode.REQUIRED) Boolean nativeTools,
		@Size(max = 48) @Schema(description = "各变量或对象工具获准外发的可见属性编码") Map<@NotBlank @Size(
				max = 64) String, @NotNull @Size(max = 10) List<@NotBlank @Size(max = 128) String>> objectFields,
		@Schema(description = "仅本轮明确允许保存正式问答，默认关闭；仅无应用变量、无工具的发布版本可选") Boolean keepHistory,
		@Size(max = 20) @Schema(description = "已映射的会话集合，键为变量名，空数组表示空集合") Map<@NotBlank @Size(
				max = 64) String, @NotNull @Size(max = 100) List<@NotBlank @Size(max = 36) String>> objectSets,
		@Valid @Schema(description = "应用运行页调用组件位置") ComponentOriginVO origin) {
	/**
	 * @return 业务输入
	 */
	public AgentRunDTO toDTO() {
		return new AgentRunDTO(requestId, sessionId, release, definition == null ? null : definition.toDTO(), question,
				history.stream().map(AgentHistoryVO::toDTO).toList(), variables, confirmed, nativeTools,
				objectFields == null ? Map.of() : Map.copyOf(objectFields), Boolean.TRUE.equals(keepHistory),
				objectSets == null ? Map.of() : Map.copyOf(objectSets));
	}

	@Override
	public String toString() {
		return "AgentRunVO[redacted]";
	}
}
