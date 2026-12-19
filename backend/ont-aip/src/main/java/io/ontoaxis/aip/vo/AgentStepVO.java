package io.ontoaxis.aip.vo;

import io.ontoaxis.aip.dto.AgentStepDTO;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 助手可观察步骤
 *
 * @param kind 调用类型
 * @param name 名称
 * @param elapsedMs 用时毫秒
 * @param page PDF 命中页，零表示无页码
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "助手可观察步骤")
public record AgentStepVO(@Schema(description = "调用类型", requiredMode = Schema.RequiredMode.REQUIRED) String kind,
		@Schema(description = "名称", requiredMode = Schema.RequiredMode.REQUIRED) String name,
		@Schema(description = "用时毫秒", requiredMode = Schema.RequiredMode.REQUIRED) Long elapsedMs,
		@Schema(description = "已选资料的 PDF 页码，零表示无页码") int page) {
	/**
	 * @param item 业务结果
	 * @return 响应视图
	 */
	public static AgentStepVO from(AgentStepDTO item) {
		return new AgentStepVO(item.kind(), item.name(), item.elapsedMs(), item.page());
	}

	@Override
	public String toString() {
		return "AgentStepVO[redacted]";
	}
}
