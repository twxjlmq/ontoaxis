package io.ontoaxis.basic.repository.impl;

import java.util.Locale;
import java.util.Optional;

import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;

import io.ontoaxis.basic.dto.IdentityDTO;
import io.ontoaxis.basic.entity.SysIdentity;
import io.ontoaxis.basic.repository.IdentityMappingRepository;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.pagination.AccessPage;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.repository.support.SimpleJpaRepository;
import org.springframework.orm.jpa.SharedEntityManagerCreator;
import org.springframework.stereotype.Repository;

/**
 * 使用JPA维护最小身份映射，返回不可变业务快照；事务与并发规则由完整业务用例负责。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Repository("identityMappingRepository")
public class JpaIdentityMappingRepository implements IdentityMappingRepository {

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
			.orElseThrow(() -> new BusinessException(403, "DATABASE_REQUIRED", "管理功能需要业务数据库"));
	}

	@Override
	public AccessPage<IdentityDTO> findIdentities(String q, int page, int size) {
		var result = new SimpleJpaRepository<>(SysIdentity.class, entityManager())
			.findAll((root, query, builder) -> builder.or(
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
		return entityManager()
			.createQuery("select count(i) from SysIdentity i where i.issuer=:issuer and i.subject=:subject", Long.class)
			.setParameter("issuer", issuer)
			.setParameter("subject", subject)
			.getSingleResult() > 0;
	}

	@Override
	public void saveIdentityMapping(AuthenticatedIdentity identity) {
		// 同一账号可能并发登录，使用原子upsert而不是先查询再保存。
		entityManager().flush();
		entityManager().createNativeQuery(
				"insert into sys_identity(issuer,subject,username,display_name) values (:issuer,:subject,:username,:displayName) on conflict(issuer,subject) do update set username=excluded.username,display_name=excluded.display_name")
			.setParameter("issuer", identity.issuer())
			.setParameter("subject", identity.subject())
			.setParameter("username", identity.username() == null ? "" : identity.username())
			.setParameter("displayName", identity.displayName() == null ? "" : identity.displayName().strip())
			.executeUpdate();
		entityManager().clear();
	}

}
