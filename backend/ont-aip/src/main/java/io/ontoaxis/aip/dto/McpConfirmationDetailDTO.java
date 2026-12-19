package io.ontoaxis.aip.dto;

import io.ontoaxis.object.dto.ActionRequestDTO;
import io.ontoaxis.object.dto.ActionResultDTO;

/**
 * 本人确认前实时计算的变更
 *
 * @param confirmation 确认信息
 * @param request 原始请求
 * @param preview 实时预检结果
 * @author 乌草坡
 * @since 0.1.0
 */
public record McpConfirmationDetailDTO(McpConfirmationDTO confirmation, ActionRequestDTO request,
		ActionResultDTO preview) {

}
