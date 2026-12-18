package io.ontoaxis.automation.vo;

import io.ontoaxis.automation.dto.AutomationPreviewDTO;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 自动化只读测试结果。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "自动化只读测试结果")
public record AutomationPreviewVO(
		@Schema(description = "是否满足条件", requiredMode = Schema.RequiredMode.REQUIRED) boolean matched,
		@Schema(description = "预检结论", requiredMode = Schema.RequiredMode.REQUIRED) String message,
		@Schema(description = "事件种类", requiredMode = Schema.RequiredMode.REQUIRED) String kind,
		@Schema(description = "来源对象或数据集", requiredMode = Schema.RequiredMode.REQUIRED) String eventId,
		@Schema(description = "版本", requiredMode = Schema.RequiredMode.REQUIRED) long eventVersion,
		@Schema(description = "函数结果", requiredMode = Schema.RequiredMode.REQUIRED) String result) {
	/**
	 * @return 自动化只读测试结果
	 */
	public static AutomationPreviewVO from(AutomationPreviewDTO item) {
		return new AutomationPreviewVO(item.matched(), item.message(), item.kind(), item.eventId(), item.eventVersion(),
				item.result());
	}
}
