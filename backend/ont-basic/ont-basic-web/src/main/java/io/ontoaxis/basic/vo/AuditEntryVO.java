package io.ontoaxis.basic.vo;

import java.time.OffsetDateTime;

import io.ontoaxis.basic.dto.AuditEntryDTO;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 审计摘要。
 *
 * @param id 审计记录标识
 * @param occurredAt 发生时间
 * @param resourceType 资源类型
 * @param resourceId 资源标识
 * @param operation 操作编码
 * @param actor 操作者显示名称
 * @param actorSubject 操作者主体
 * @param actorIssuer 操作者身份来源
 * @param target 受影响的用户
 * @param resourceName 变更资源名称或群组路径
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "审计摘要")
public record AuditEntryVO(@Schema(description = "审计记录标识", requiredMode = Schema.RequiredMode.REQUIRED) String id,
		@Schema(description = "发生时间", requiredMode = Schema.RequiredMode.REQUIRED) OffsetDateTime occurredAt,
		@Schema(description = "资源类型", requiredMode = Schema.RequiredMode.REQUIRED) String resourceType,
		@Schema(description = "资源标识", requiredMode = Schema.RequiredMode.REQUIRED) String resourceId,
		@Schema(description = "操作编码", requiredMode = Schema.RequiredMode.REQUIRED) String operation,
		@Schema(description = "操作者显示名称", requiredMode = Schema.RequiredMode.REQUIRED) String actor,
		@Schema(description = "操作者主体", requiredMode = Schema.RequiredMode.NOT_REQUIRED,
				nullable = true) String actorSubject,
		@Schema(description = "操作者身份来源", requiredMode = Schema.RequiredMode.NOT_REQUIRED,
				nullable = true) String actorIssuer,
		@Schema(description = "受影响的用户", requiredMode = Schema.RequiredMode.NOT_REQUIRED, nullable = true) String target,
		@Schema(description = "变更资源名称或群组路径", requiredMode = Schema.RequiredMode.NOT_REQUIRED,
				nullable = true) String resourceName) {
	/**
	 * 从只读投影创建审计摘要。
	 * @param entry 审计条目
	 * @return 展示数据
	 */
	public static AuditEntryVO fromDTO(AuditEntryDTO entry) {
		return new AuditEntryVO(entry.id(), entry.occurredAt(), entry.resourceType(), entry.resourceId(),
				entry.operation(), entry.actor(), entry.actorSubject(), entry.actorIssuer(), entry.target(),
				entry.resourceName());
	}
}
