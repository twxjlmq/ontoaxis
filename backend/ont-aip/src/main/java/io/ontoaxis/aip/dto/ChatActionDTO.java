package io.ontoaxis.aip.dto;

import java.util.List;

import io.ontoaxis.object.dto.ActionRequestDTO;

/**
 * 同一次预检和确认使用的动作及其依据。
 *
 * @param request 动作参数、幂等标识和预期版本
 * @param references 用户选择的正式知识版本
 * @author 乌草坡
 * @since 0.1.0
 */
public record ChatActionDTO(ActionRequestDTO request, List<ChatReferenceDTO> references) {

	@Override
	public String toString() {
		return "ChatActionDTO[redacted]";
	}
}
