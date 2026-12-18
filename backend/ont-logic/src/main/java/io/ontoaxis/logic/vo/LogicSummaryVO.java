package io.ontoaxis.logic.vo;

import io.ontoaxis.core.dto.RecordAuditDTO;
import io.ontoaxis.logic.dto.LogicSummaryDTO;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 函数摘要。
 *
 * @param id 函数标识
 * @param code 函数 API 名称
 * @param name 显示名称
 * @param description 函数说明
 * @param owner 负责人
 * @param version 工作定义版本
 * @param release 发布序号，零表示未发布
 * @param changed 存在未发布变动
 * @param audit 记录审计信息
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "函数摘要")
public record LogicSummaryVO(@Schema(description = "函数标识", requiredMode = Schema.RequiredMode.REQUIRED) String id,
		@Schema(description = "函数 API 名称", requiredMode = Schema.RequiredMode.REQUIRED) String code,
		@Schema(description = "显示名称", requiredMode = Schema.RequiredMode.REQUIRED) String name,
		@Schema(description = "函数说明", requiredMode = Schema.RequiredMode.REQUIRED) String description,
		@Schema(description = "负责人", requiredMode = Schema.RequiredMode.REQUIRED) String owner,
		@Schema(description = "工作定义版本", requiredMode = Schema.RequiredMode.REQUIRED) long version,
		@Schema(description = "发布序号，零表示未发布", requiredMode = Schema.RequiredMode.REQUIRED) long release,
		@Schema(description = "存在未发布变动", requiredMode = Schema.RequiredMode.REQUIRED) boolean changed,
		@Schema(description = "记录审计信息", requiredMode = Schema.RequiredMode.REQUIRED) RecordAuditDTO audit) {

	/**
	 * @param source 函数服务返回的数据
	 * @return 函数摘要视图
	 */
	public static LogicSummaryVO from(LogicSummaryDTO source) {
		return new LogicSummaryVO(source.id(), source.code(), source.name(), source.description(), source.owner(),
				source.version(), source.release(), source.changed(), source.audit());
	}

}
