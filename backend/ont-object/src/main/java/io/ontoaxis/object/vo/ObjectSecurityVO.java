package io.ontoaxis.object.vo;

import jakarta.validation.constraints.NotNull;

import java.util.List;
import io.ontoaxis.core.dto.RecordAuditDTO;
import io.ontoaxis.object.dto.ObjectSecurityDTO;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 对象类型安全策略。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "对象类型安全策略")
public record ObjectSecurityVO(
		@Schema(description = "策略并发版本", requiredMode = Schema.RequiredMode.REQUIRED) long version,
		@Schema(description = "当前类型版本", requiredMode = Schema.RequiredMode.REQUIRED) long typeVersion,
		@Schema(description = "是否启用", requiredMode = Schema.RequiredMode.REQUIRED) boolean enabled,
		@Schema(description = "类型已变更，原策略须重新核验", requiredMode = Schema.RequiredMode.REQUIRED) boolean stale,
		@Schema(description = "访问规则",
				requiredMode = Schema.RequiredMode.REQUIRED) List<@NotNull ObjectSecurityRuleVO> rules,
		@Schema(description = "属性模板",
				requiredMode = Schema.RequiredMode.REQUIRED) List<@NotNull ObjectSecurityMaskVO> masks,
		@Schema(description = "审计信息", nullable = true) RecordAuditDTO audit) {

	/** 返回策略视图。 */
	public static ObjectSecurityVO from(ObjectSecurityDTO v) {
		return new ObjectSecurityVO(v.version(), v.typeVersion(), v.enabled(), v.stale(),
				v.rules().stream().map(ObjectSecurityRuleVO::from).toList(),
				v.masks().stream().map(ObjectSecurityMaskVO::from).toList(), v.audit());
	}
}
