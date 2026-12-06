package io.ontoaxis.access.repository.impl;

import java.util.Optional;

import io.ontoaxis.access.repository.IdentityMappingRepository;
import io.ontoaxis.access.service.AccessPage;
import io.ontoaxis.access.service.IdentityView;
import io.ontoaxis.platform.persistence.jooq.AbstractJooqRepository;
import io.ontoaxis.platform.security.identity.AuthenticatedIdentity;
import io.ontoaxis.platform.web.BusinessException;
import org.jooq.Condition;
import org.jooq.DSLContext;
import org.jooq.Record;

import static io.ontoaxis.access.jooq.Tables.ONT_IDENTITY;

/**
 * 管理经过验证的最小身份映射。
 *
 * @see AbstractJooqRepository
 * @author 乌草坡
 * @since 0.1.0
 */
public class JooqIdentityMappingRepository extends AbstractJooqRepository implements IdentityMappingRepository {

	/**
	 * 创建持久化设施。
	 * @param dslContext 可缺省业务数据源
	 */
	public JooqIdentityMappingRepository(Optional<DSLContext> dslContext) {
		super(dslContext, () -> new BusinessException(403, "DATABASE_REQUIRED", "管理功能需要业务数据库"));
	}

	/**
	 * 转换最小身份目录投影。
	 * @param row 身份记录
	 * @return 稳定身份引用及显示用户名
	 */
	private IdentityView mapIdentity(Record row) {
		return new IdentityView(row.get(ONT_IDENTITY.ISSUER), row.get(ONT_IDENTITY.SUBJECT),
				row.get(ONT_IDENTITY.USERNAME), row.get(ONT_IDENTITY.DISPLAY_NAME));
	}

	@Override
	public AccessPage<IdentityView> findIdentities(String q, int page, int size) {
		Condition condition = ONT_IDENTITY.DISPLAY_NAME.containsIgnoreCase(q)
			.or(ONT_IDENTITY.USERNAME.containsIgnoreCase(q))
			.or(ONT_IDENTITY.SUBJECT.containsIgnoreCase(q));
		return new AccessPage<>(requireDslContext().selectFrom(ONT_IDENTITY)
			.where(condition)
			.orderBy(ONT_IDENTITY.ISSUER, ONT_IDENTITY.SUBJECT)
			.limit(size)
			.offset((page - 1) * size)
			.fetch(this::mapIdentity), requireDslContext().fetchCount(ONT_IDENTITY, condition));
	}

	@Override
	public boolean existsIdentity(String issuer, String subject) {
		return requireDslContext().fetchExists(ONT_IDENTITY,
				ONT_IDENTITY.ISSUER.eq(issuer).and(ONT_IDENTITY.SUBJECT.eq(subject)));
	}

	@Override
	public void saveIdentityMapping(AuthenticatedIdentity identity) {
		String username = identity.username() == null ? "" : identity.username();
		String displayName = identity.displayName() == null ? "" : identity.displayName().strip();
		requireDslContext().insertInto(ONT_IDENTITY)
			.set(ONT_IDENTITY.ISSUER, identity.issuer())
			.set(ONT_IDENTITY.SUBJECT, identity.subject())
			.set(ONT_IDENTITY.USERNAME, username)
			.set(ONT_IDENTITY.DISPLAY_NAME, displayName)
			.onConflict(ONT_IDENTITY.ISSUER, ONT_IDENTITY.SUBJECT)
			.doUpdate()
			.set(ONT_IDENTITY.USERNAME, username)
			.set(ONT_IDENTITY.DISPLAY_NAME, displayName)
			.execute();
	}

}
