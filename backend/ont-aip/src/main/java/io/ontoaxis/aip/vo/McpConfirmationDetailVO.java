package io.ontoaxis.aip.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import io.ontoaxis.object.vo.ActionRequestVO;
import io.ontoaxis.object.vo.ActionResultVO;

/**
 * 本人确认前实时计算的变更
 *
 * @param confirmation 确认信息
 * @param request 原始请求
 * @param preview 实时预检结果
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "本人确认前实时计算的变更")
public record McpConfirmationDetailVO(
		@Schema(description = "确认信息", requiredMode = Schema.RequiredMode.REQUIRED) McpConfirmationVO confirmation,
		@Schema(description = "原始请求", requiredMode = Schema.RequiredMode.REQUIRED) ActionRequestVO request,
		@Schema(description = "实时预检结果", requiredMode = Schema.RequiredMode.REQUIRED) ActionResultVO preview) {

}
