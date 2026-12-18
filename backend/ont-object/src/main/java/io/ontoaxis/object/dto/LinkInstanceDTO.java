package io.ontoaxis.object.dto;

import io.ontoaxis.core.dto.RecordAuditDTO;
import java.time.Instant;
import java.util.Map;

/**
 * 双向关联实例与业务有效区间。
 *
 * @param id 关联实例标识
 * @param typeId 关联类型标识
 * @param sourceId 来源对象标识
 * @param targetId 目标对象标识
 * @param sourceTypeId 来源类型标识
 * @param targetTypeId 目标类型标识
 * @param sourceTitle 来源对象标题
 * @param targetTitle 目标对象标题
 * @param forwardName 正向名称
 * @param reverseName 反向名称
 * @param version 实例并发版本
 * @param release 写入时的关联类型版本
 * @param runId 建立此关系的运行
 * @param properties 关联属性
 * @param validFrom 生效时间
 * @param validTo 失效时间，可空
 * @param audit 记录审计信息
 * @author 乌草坡
 * @since 0.1.0
 */
public record LinkInstanceDTO(String id, String typeId, String sourceId, String targetId, String sourceTypeId,
		String targetTypeId, String sourceTitle, String targetTitle, String forwardName, String reverseName,
		long version, long release, String runId, Map<String, String> properties, Instant validFrom, Instant validTo,
		RecordAuditDTO audit) {
}
