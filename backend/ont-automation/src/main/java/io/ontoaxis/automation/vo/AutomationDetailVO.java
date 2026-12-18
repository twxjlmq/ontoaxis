package io.ontoaxis.automation.vo;

import io.ontoaxis.automation.dto.AutomationDetailDTO;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 自动化规则详情。
 *
 * @param summary 规则摘要
 * @param definition 工作定义或指定发布快照
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "自动化规则详情")
public record AutomationDetailVO(
		@Schema(description = "规则摘要", requiredMode = Schema.RequiredMode.REQUIRED) AutomationSummaryVO summary,
		@Schema(description = "工作定义或指定发布快照",
				requiredMode = Schema.RequiredMode.REQUIRED) AutomationDefinitionVO definition) {

	/**
	 * @param source 服务返回的自动化规则详情
	 * @return 对外视图
	 */
	public static AutomationDetailVO from(AutomationDetailDTO source) {
		return new AutomationDetailVO(AutomationSummaryVO.from(source.summary()),
				AutomationDefinitionVO.from(source.definition()));
	}

}
