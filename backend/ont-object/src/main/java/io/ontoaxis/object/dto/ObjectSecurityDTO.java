package io.ontoaxis.object.dto;

import java.util.List;
import io.ontoaxis.core.dto.RecordAuditDTO;

/**
 * 对象类型安全策略。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public record ObjectSecurityDTO(long version, long typeVersion, boolean enabled, boolean stale,
		List<ObjectSecurityRuleDTO> rules, List<ObjectSecurityMaskDTO> masks, RecordAuditDTO audit) {
	/** 提交和预览使用当前类型版本，过期状态只从已保存的记录计算。 */
	public ObjectSecurityDTO(long version, long typeVersion, boolean enabled, List<ObjectSecurityRuleDTO> rules,
			List<ObjectSecurityMaskDTO> masks, RecordAuditDTO audit) {
		this(version, typeVersion, enabled, false, rules, masks, audit);
	}
}
