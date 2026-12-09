package io.ontoaxis.system.repository.impl;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;

import io.ontoaxis.platform.dto.OperationAuditDTO;
import io.ontoaxis.platform.repository.jooq.AbstractJooqRepository;
import io.ontoaxis.platform.web.BusinessException;
import io.ontoaxis.system.repository.OperationAuditRepository;
import org.jooq.DSLContext;
import org.jooq.JSONB;

import static io.ontoaxis.system.jooq.Tables.ONT_OPERATION_AUDIT;

/**
 * 使用系统模块生成表定义写入统一管理审计，不引用业务表外键。
 *
 * @see AbstractJooqRepository
 * @author 乌草坡
 * @since 0.1.0
 */
public class JooqOperationAuditRepository extends AbstractJooqRepository implements OperationAuditRepository {

	/**
	 * 创建事务审计仓储。
	 * @param dslContext 与调用方共享事务的数据库上下文，缺少时审计写入失败关闭
	 */
	public JooqOperationAuditRepository(Optional<DSLContext> dslContext) {
		super(dslContext, () -> new BusinessException(503, "AUDIT_UNAVAILABLE", "操作审计需要业务数据库"));
	}

	@Override
	public void insertOperation(OperationAuditDTO audit, String previousJson, String resultingJson) {
		DSLContext context = requireDslContext();
		context.insertInto(ONT_OPERATION_AUDIT)
			.set(ONT_OPERATION_AUDIT.ID, UUID.randomUUID())
			.set(ONT_OPERATION_AUDIT.RESOURCE_TYPE, audit.resourceType())
			.set(ONT_OPERATION_AUDIT.RESOURCE_ID, audit.resourceId())
			.set(ONT_OPERATION_AUDIT.OPERATION, audit.operation())
			.set(ONT_OPERATION_AUDIT.ACTOR_ISSUER, audit.actor().issuer())
			.set(ONT_OPERATION_AUDIT.ACTOR_SUBJECT, audit.actor().subject())
			.set(ONT_OPERATION_AUDIT.TARGET_ISSUER,
					audit.targetIdentity() == null ? null : audit.targetIdentity().issuer())
			.set(ONT_OPERATION_AUDIT.TARGET_SUBJECT,
					audit.targetIdentity() == null ? null : audit.targetIdentity().subject())
			.set(ONT_OPERATION_AUDIT.SUMMARY, audit.summary())
			.set(ONT_OPERATION_AUDIT.RESOURCE_VERSION, audit.resourceVersion())
			.set(ONT_OPERATION_AUDIT.PREVIOUS_STATE, previousJson == null ? null : JSONB.valueOf(previousJson))
			.set(ONT_OPERATION_AUDIT.RESULTING_STATE, resultingJson == null ? null : JSONB.valueOf(resultingJson))
			.set(ONT_OPERATION_AUDIT.OCCURRED_AT, OffsetDateTime.now(ZoneOffset.UTC))
			.execute();
	}

}
