package io.ontoaxis.basic.dto;

import java.time.OffsetDateTime;

/**
 * 只读审计列表投影，不返回原始变更快照。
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
public record AuditEntryDTO(String id, OffsetDateTime occurredAt, String resourceType, String resourceId,
		String operation, String actor, String actorSubject, String actorIssuer, String target, String resourceName) {

}
