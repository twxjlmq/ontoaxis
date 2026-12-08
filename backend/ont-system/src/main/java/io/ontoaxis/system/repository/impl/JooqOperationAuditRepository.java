package io.ontoaxis.system.repository.impl;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;

import io.ontoaxis.platform.audit.OperationAuditEvent;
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
	public void insertOperation(OperationAuditEvent event, String previousJson, String resultingJson) {
		DSLContext context = requireDslContext();
		context.insertInto(ONT_OPERATION_AUDIT)
			.set(ONT_OPERATION_AUDIT.ID, UUID.randomUUID())
			.set(ONT_OPERATION_AUDIT.RESOURCE_TYPE, event.resourceType())
			.set(ONT_OPERATION_AUDIT.RESOURCE_ID, event.resourceId())
			.set(ONT_OPERATION_AUDIT.OPERATION, event.operation())
			.set(ONT_OPERATION_AUDIT.ACTOR_ISSUER, event.actor().issuer())
			.set(ONT_OPERATION_AUDIT.ACTOR_SUBJECT, event.actor().subject())
			.set(ONT_OPERATION_AUDIT.TARGET_ISSUER,
					event.targetIdentity() == null ? null : event.targetIdentity().issuer())
			.set(ONT_OPERATION_AUDIT.TARGET_SUBJECT,
					event.targetIdentity() == null ? null : event.targetIdentity().subject())
			.set(ONT_OPERATION_AUDIT.SUMMARY, event.summary())
			.set(ONT_OPERATION_AUDIT.RESOURCE_VERSION, event.resourceVersion())
			.set(ONT_OPERATION_AUDIT.PREVIOUS_STATE, previousJson == null ? null : JSONB.valueOf(previousJson))
			.set(ONT_OPERATION_AUDIT.RESULTING_STATE, resultingJson == null ? null : JSONB.valueOf(resultingJson))
			.set(ONT_OPERATION_AUDIT.OCCURRED_AT, OffsetDateTime.now(ZoneOffset.UTC))
			.execute();
	}

}
