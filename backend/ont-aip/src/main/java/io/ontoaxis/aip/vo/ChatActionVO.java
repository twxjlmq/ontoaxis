package io.ontoaxis.aip.vo;

import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import com.fasterxml.jackson.annotation.JsonAnySetter;
import io.ontoaxis.aip.dto.ChatActionDTO;
import io.ontoaxis.object.vo.ActionRequestVO;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 用户在当前会话准备提交的动作。
 *
 * @param request 动作参数、目标及预期版本
 * @param references 选作依据的正式知识版本
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "会话中的动作建议")
public record ChatActionVO(
		@NotNull @Valid @Schema(description = "动作参数及预期版本",
				requiredMode = Schema.RequiredMode.REQUIRED) ActionRequestVO request,
		@NotNull @Size(max = 3) @Schema(description = "选作依据的知识版本",
				requiredMode = Schema.RequiredMode.REQUIRED) List<@Valid @NotNull ChatReferenceVO> references) {

	/**
	 * @return 交给动作服务校验的参数和引用
	 */
	public ChatActionDTO toDTO() {
		return new ChatActionDTO(request.toDTO(), references.stream().map(ChatReferenceVO::toDTO).toList());
	}

	/**
	 * @param key 未声明字段
	 * @param value 未知输入
	 */
	@JsonAnySetter
	void rejectUnknownField(String key, Object value) {
		throw new IllegalArgumentException("动作建议包含未声明的字段");
	}

	@Override
	public String toString() {
		return "ChatActionVO[redacted]";
	}
}
