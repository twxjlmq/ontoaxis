package io.ontoaxis.basic.repository.impl;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import jakarta.persistence.EntityManager;
import jakarta.persistence.Query;
import jakarta.persistence.TypedQuery;

import io.ontoaxis.basic.audit.AuditCategory;
import io.ontoaxis.basic.dto.AuditEntryDTO;
import io.ontoaxis.basic.entity.SysChangeAuditLog;
import io.ontoaxis.basic.repository.ChangeAuditLogRepository;
import io.ontoaxis.core.dto.ChangeAuditLogDTO;
import io.ontoaxis.core.dto.UserDataScopeDTO;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.pagination.AccessPage;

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
		row.setActorIssuer(audit.actor() == null ? null : audit.actor().issuer());
		row.setActorSubject(audit.actor() == null ? null : audit.actor().subject());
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

	@Override
	public AccessPage<AuditEntryDTO> findEntries(UserDataScopeDTO scope, AuditCategory category, String query,
			OffsetDateTime start, OffsetDateTime end, int page, int pageSize) {
		if (scope == null || (!scope.all() && scope.userIds().isEmpty())) {
			return new AccessPage<>(List.of(), 0);
		}
		String categoryFilter = switch (category) {
			case OPERATION -> "l.resourceType in ('MENU','OPERATION_TYPE','PARAMETER','DICTIONARY',"
					+ "'DATA_SOURCE','SOURCE_FILE','SOURCE_FOLDER','RAW_TABLE','API_ENDPOINT','SOURCE_SYNC_PLAN',"
					+ "'ONLINE_DOCUMENT','SOURCE_VERSION','PIPELINE_FLOW','DATASET','OBJECT_TYPE')";
			case LOGIN -> "l.resourceType='SESSION' and l.operation<>'ACCESS_DENIED'";
			case SECURITY ->
				"(l.resourceType in ('ROLE','ROLE_DATA_SCOPE','IDENTITY','PERSONAL_TOKEN','MACHINE_APPLICATION') or (l.resourceType='SESSION' and l.operation in ('LOGIN_FAILURE','AUTHORIZATION_FAILURE','IDENTITY_NOT_ADMITTED','ACCESS_DENIED','AUTHENTICATION_EXPIRED')))";
		};
		String from = """
				from SysChangeAuditLog l
				left join SysIdentity a on a.issuer=l.actorIssuer and a.subject=l.actorSubject
				left join SysIdentity t on t.issuer=l.targetIssuer and t.subject=l.targetSubject
				where
				""" + categoryFilter;
		// 仅匿名登录失败没有操作者，限全量审计权限查看；目标用户不参与授权。
		from += scope.all() ? """
				 and ((l.actorIssuer=:issuer and trim(l.actorSubject)<>'')
				 or (l.actorIssuer is null and l.actorSubject is null
				 and l.resourceType='SESSION' and l.operation='LOGIN_FAILURE'))
				""" : " and l.actorIssuer=:issuer and l.actorSubject in :subjects";
		if (start != null)
			from += " and l.occurredAt>=:start";
		if (end != null)
			from += " and l.occurredAt<:end";
		if (!query.isEmpty())
			from += """
					 and locate(lower(:keyword),lower(cast(function('concat_ws',' ',a.displayName,a.username,l.actorSubject,t.displayName,t.username,l.targetSubject,l.resourceType,l.operation,l.resourceId,
					 function('jsonb_extract_path_text',coalesce(l.resultingState,l.previousState),'name'),
					 function('jsonb_extract_path_text',coalesce(l.resultingState,l.previousState),'path')) as String)))>0
					""";
		String projection = """
				select new io.ontoaxis.basic.dto.AuditEntryDTO(l.id,l.occurredAt,l.resourceType,l.resourceId,l.operation,
				coalesce(nullif(a.displayName,''),nullif(a.username,''),l.actorSubject,'未认证'),
				l.actorSubject,l.actorIssuer,coalesce(nullif(t.displayName,''),nullif(t.username,''),l.targetSubject),
				coalesce(cast(function('jsonb_extract_path_text',coalesce(l.resultingState,l.previousState),'name') as String),
				cast(function('jsonb_extract_path_text',coalesce(l.resultingState,l.previousState),'path') as String),
				cast(function('jsonb_extract_path_text',coalesce(l.resultingState,l.previousState),'code') as String)))
				""";
		EntityManager manager = requireEntityManager();
		TypedQuery<Long> count = manager.createQuery("select count(l) " + from, Long.class);
		TypedQuery<AuditEntryDTO> rows = manager
			.createQuery(projection + from + " order by l.occurredAt desc,l.id desc", AuditEntryDTO.class);
		for (Query statement : List.of(count, rows)) {
			statement.setParameter("issuer", scope.issuer());
			if (!scope.all()) {
				statement.setParameter("subjects", scope.userIds());
			}
			if (start != null)
				statement.setParameter("start", start);
			if (end != null)
				statement.setParameter("end", end);
			if (!query.isEmpty())
				statement.setParameter("keyword", query);
		}
		long total = count.getSingleResult();
		List<AuditEntryDTO> items = rows.setFirstResult((page - 1) * pageSize).setMaxResults(pageSize).getResultList();
		return new AccessPage<>(items, total);
	}

}
