package io.ontoaxis.basic.repository.impl;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;

import jakarta.persistence.EntityManager;

import io.ontoaxis.basic.entity.SysChangeAuditLog;
import io.ontoaxis.basic.repository.ChangeAuditLogRepository;
import io.ontoaxis.core.dto.ChangeAuditLogDTO;
import io.ontoaxis.core.exception.BusinessException;

import org.springframework.stereotype.Repository;

/**
 * 使用JPA维护普通操作审计，返回不可变业务快照；事务与并发规则由完整业务用例负责。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Repository("changeAuditLogRepository")
public class JpaChangeAuditLogRepository implements ChangeAuditLogRepository {

	private final Optional<EntityManager> entityManager;

	/**
	 * @param entityManager Spring Data 提供的事务感知实体管理器，未配置数据库时为空
	 */
	public JpaChangeAuditLogRepository(Optional<EntityManager> entityManager) {
		this.entityManager = entityManager;
	}

	/**
	 * @return 当前事务共享的实体管理器，缺少数据库时按业务场景拒绝访问
	 */
	private EntityManager requireEntityManager() {
		return this.entityManager.orElseThrow(() -> new BusinessException(503, "AUDIT_UNAVAILABLE", "操作审计需要业务数据库"));
	}

	@Override
	public void insertChangeLog(ChangeAuditLogDTO audit, String previousJson, String resultingJson) {
		var row = new SysChangeAuditLog();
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
		requireEntityManager().persist(row);
		requireEntityManager().flush();
	}

}
