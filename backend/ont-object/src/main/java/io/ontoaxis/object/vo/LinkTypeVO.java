package io.ontoaxis.object.vo;

import io.ontoaxis.core.dto.RecordAuditDTO;
import io.ontoaxis.object.dto.LinkTypeDTO;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 关联类型版本。
 *
 * @param id 关联类型标识
 * @param version 定义版本
 * @param sourceTypeName 来源类型名称
 * @param targetTypeName 目标类型名称
 * @param definition 映射与基数
 * @param audit 记录审计信息
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "关联类型版本")
public record LinkTypeVO(@Schema(description = "关联类型标识", requiredMode = Schema.RequiredMode.REQUIRED) String id,
		@Schema(description = "定义版本", requiredMode = Schema.RequiredMode.REQUIRED) long version,
		@Schema(description = "来源类型名称", requiredMode = Schema.RequiredMode.REQUIRED) String sourceTypeName,
		@Schema(description = "目标类型名称", requiredMode = Schema.RequiredMode.REQUIRED) String targetTypeName,
		@Schema(description = "映射与基数", requiredMode = Schema.RequiredMode.REQUIRED) LinkDefinitionVO definition,
		@Schema(description = "记录审计信息", requiredMode = Schema.RequiredMode.REQUIRED) RecordAuditDTO audit) {

	/**
	 * 将业务结果转换为接口视图。
	 * @param value 关联服务返回值
	 * @return 对外视图
	 */
	public static LinkTypeVO from(LinkTypeDTO value) {
		return new LinkTypeVO(value.id(), value.version(), value.sourceTypeName(), value.targetTypeName(),
				LinkDefinitionVO.from(value.definition()), value.audit());
	}
}
