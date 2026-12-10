package io.ontoaxis.basic.repository.impl;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.UUID;

import io.ontoaxis.core.dto.OperationAuditDTO;
import io.ontoaxis.core.repository.jpa.JpaOperations;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.basic.entity.SysOperationAudit;
import io.ontoaxis.basic.repository.OperationAuditRepository;

import org.springframework.stereotype.Repository;

/**
 * 使用JPA维护普通操作审计，返回不可变业务快照；事务与并发规则由完整业务用例负责。
 *
 * @see JpaOperations
 * @author 乌草坡
 * @since 0.1.0
 */
@Repository("operationAuditRepository")
public class JpaOperationAuditRepository extends JpaOperations<SysOperationAudit, String>
		implements OperationAuditRepository {

	/**
	 * 复用Spring管理的共享实体工厂，不创建独立数据源。
	 */
	public JpaOperationAuditRepository() {
		super(() -> new BusinessException(503, "AUDIT_UNAVAILABLE", "操作审计需要业务数据库"));
	}

	@Override
	public void insertOperation(OperationAuditDTO audit, String previousJson, String resultingJson) {
		var row = new SysOperationAudit();
		row.setId(UUID.randomUUID().toString());
		row.setResourceType(audit.resourceType());
		row.setResourceId(audit.resourceId());
		row.setOperation(audit.operation());
		row.setActorIssuer(audit.actor().issuer());
		row.setActorSubject(audit.actor().subject());
		row.setTargetIssuer(audit.targetIdentity() == null ? null : audit.targetIdentity().issuer());
		row.setTargetSubject(audit.targetIdentity() == null ? null : audit.targetIdentity().subject());
		row.setSummary(audit.summary());
		row.setResourceVersion(audit.resourceVersion());
		row.setPreviousState(previousJson);
		row.setResultingState(resultingJson);
		row.setOccurredAt(OffsetDateTime.now(ZoneOffset.UTC));
		persist(row);
	}

}
