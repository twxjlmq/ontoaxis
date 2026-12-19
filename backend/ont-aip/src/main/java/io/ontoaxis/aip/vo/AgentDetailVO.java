package io.ontoaxis.aip.vo;

import io.ontoaxis.aip.dto.AgentDetailDTO;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 助手版本详情。
 *
 * @param summary 摘要
 * @param definition 助手配置
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "助手版本详情")
public record AgentDetailVO(
		@Schema(description = "摘要", requiredMode = Schema.RequiredMode.REQUIRED) AgentSummaryVO summary,
		@Schema(description = "助手配置", requiredMode = Schema.RequiredMode.REQUIRED) AgentDefinitionVO definition) {
	/**
	 * @param item 助手版本详情
	 * @return 接口视图
	 */
	public static AgentDetailVO from(AgentDetailDTO item) {
		return new AgentDetailVO(AgentSummaryVO.from(item.summary()), AgentDefinitionVO.from(item.definition()));
	}
}
