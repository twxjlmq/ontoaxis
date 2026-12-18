package io.ontoaxis.automation.vo;

import io.ontoaxis.automation.dto.AutomationSummaryDTO;
import io.ontoaxis.core.dto.RecordAuditDTO;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 自动化规则摘要。
 *
 * @param id 规则标识
 * @param name 规则名称
 * @param description 说明
 * @param owner 负责人和执行人
 * @param version 工作版本
 * @param release 发布序号，未发布时为零
 * @param changed 是否有未发布的变动
 * @param enabled 该版本是否启用
 * @param audit 创建和最近更新记录
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "自动化规则摘要")
public record AutomationSummaryVO(@Schema(description = "规则标识", requiredMode = Schema.RequiredMode.REQUIRED) String id,
		@Schema(description = "规则名称", requiredMode = Schema.RequiredMode.REQUIRED) String name,
		@Schema(description = "说明", requiredMode = Schema.RequiredMode.REQUIRED) String description,
		@Schema(description = "负责人和执行人", requiredMode = Schema.RequiredMode.REQUIRED) String owner,
		@Schema(description = "工作版本", requiredMode = Schema.RequiredMode.REQUIRED) long version,
		@Schema(description = "发布序号，未发布时为零", requiredMode = Schema.RequiredMode.REQUIRED) long release,
		@Schema(description = "是否有未发布的变动", requiredMode = Schema.RequiredMode.REQUIRED) boolean changed,
		@Schema(description = "该版本是否启用", requiredMode = Schema.RequiredMode.REQUIRED) boolean enabled,
		@Schema(description = "创建和最近更新记录", requiredMode = Schema.RequiredMode.REQUIRED) RecordAuditDTO audit) {

	/**
	 * @param source 服务返回的自动化规则摘要
	 * @return 对外视图
	 */
	public static AutomationSummaryVO from(AutomationSummaryDTO source) {
		return new AutomationSummaryVO(source.id(), source.name(), source.description(), source.owner(),
				source.version(), source.release(), source.changed(), source.enabled(), source.audit());
	}

}
