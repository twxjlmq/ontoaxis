package io.ontoaxis.basic.repository.impl;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;

import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;

import io.ontoaxis.basic.entity.SysChangeAuditLog;
import io.ontoaxis.basic.repository.ChangeAuditLogRepository;
import io.ontoaxis.core.dto.ChangeAuditLogDTO;
import io.ontoaxis.core.exception.BusinessException;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.orm.jpa.SharedEntityManagerCreator;
import org.springframework.stereotype.Repository;

/**
 * 使用JPA维护普通操作审计，返回不可变业务快照；事务与并发规则由完整业务用例负责。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Repository("changeAuditLogRepository")
public class JpaChangeAuditLogRepository implements ChangeAuditLogRepository {

	private Optional<EntityManager> sharedEntityManager = Optional.empty();

	/**
	 * @param factory 应用配置的实体工厂，可缺省
	 */
	@Autowired
	void setEntityManagerFactory(Optional<EntityManagerFactory> factory) {
		this.sharedEntityManager = factory.map(SharedEntityManagerCreator::createSharedEntityManager);
	}

	/**
	 * @return Spring 管理的事务感知实体管理器
	 */
	private EntityManager entityManager() {
		return this.sharedEntityManager
			.orElseThrow(() -> new BusinessException(503, "AUDIT_UNAVAILABLE", "操作审计需要业务数据库"));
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
		entityManager().persist(row);
		entityManager().flush();
	}

}
