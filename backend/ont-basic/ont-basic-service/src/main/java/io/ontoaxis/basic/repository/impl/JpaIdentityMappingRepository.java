package io.ontoaxis.basic.repository.impl;

import java.util.Locale;

import io.ontoaxis.core.repository.jpa.JpaOperations;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.core.pagination.AccessPage;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.basic.dto.IdentityDTO;
import io.ontoaxis.basic.entity.SysIdentity;
import io.ontoaxis.basic.repository.IdentityMappingRepository;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Repository;

/**
 * 使用JPA维护最小身份映射，返回不可变业务快照；事务与并发规则由完整业务用例负责。
 *
 * @see JpaOperations
 * @author 乌草坡
 * @since 0.1.0
 */
@Repository("identityMappingRepository")
public class JpaIdentityMappingRepository extends JpaOperations<SysIdentity, String>
		implements IdentityMappingRepository {

	/**
	 * 复用Spring管理的共享实体工厂，不创建独立数据源。
	 */
	public JpaIdentityMappingRepository() {
		super(() -> new BusinessException(403, "DATABASE_REQUIRED", "管理功能需要业务数据库"));
	}

	@Override
	public AccessPage<IdentityDTO> findIdentities(String q, int page, int size) {
		var result = entities().findAll((root, query, builder) -> builder.or(
				builder.gt(builder.locate(builder.lower(root.get("username")), q.toLowerCase(Locale.ROOT)), 0),
				builder.gt(builder.locate(builder.lower(root.get("displayName")), q.toLowerCase(Locale.ROOT)), 0),
				builder.gt(builder.locate(builder.lower(root.get("subject")), q.toLowerCase(Locale.ROOT)), 0)),
				PageRequest.of(page - 1, size, Sort.by("issuer", "subject")));
		return new AccessPage<>(result.getContent()
			.stream()
			.map(row -> new IdentityDTO(row.getIssuer(), row.getSubject(), row.getUsername(), row.getDisplayName()))
			.toList(), result.getTotalElements());
	}

	@Override
	public boolean existsIdentity(String issuer, String subject) {
		return query("select count(i) from SysIdentity i where i.issuer=:issuer and i.subject=:subject", Long.class,
				"issuer", issuer, "subject", subject)
			.getSingleResult() > 0;
	}

	@Override
	public void saveIdentityMapping(AuthenticatedIdentity identity) {
		// 同一账号可能并发登录，使用原子upsert而不是先查询再保存。
		nativeUpdate(
				"insert into sys_identity(issuer,subject,username,display_name) values (:issuer,:subject,:username,:displayName) on conflict(issuer,subject) do update set username=excluded.username,display_name=excluded.display_name",
				"issuer", identity.issuer(), "subject", identity.subject(), "username",
				identity.username() == null ? "" : identity.username(), "displayName",
				identity.displayName() == null ? "" : identity.displayName().strip());
	}

}
