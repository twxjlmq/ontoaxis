package io.ontoaxis.system.repository.impl;

import java.time.OffsetDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import io.ontoaxis.platform.repository.jooq.AbstractJooqRepository;
import io.ontoaxis.platform.security.identity.AuthenticatedIdentity;
import io.ontoaxis.platform.web.BusinessException;
import io.ontoaxis.system.model.IdentityModel;
import io.ontoaxis.system.repository.SubjectRoleRepository;
import org.jooq.DSLContext;

import static io.ontoaxis.system.jooq.Tables.ONT_IDENTITY;
import static io.ontoaxis.system.jooq.Tables.ONT_ROLE;
import static io.ontoaxis.system.jooq.Tables.ONT_SUBJECT_ROLE;

/**
 * 保存身份角色关联并查询有效角色。
 *
 * @see AbstractJooqRepository
 * @author 乌草坡
 * @since 0.1.0
 */
public class JooqSubjectRoleRepository extends AbstractJooqRepository implements SubjectRoleRepository {

	/**
	 * 创建持久化设施。
	 * @param dslContext 可缺省业务数据源
	 */
	public JooqSubjectRoleRepository(Optional<DSLContext> dslContext) {
		super(dslContext, () -> new BusinessException(403, "DATABASE_REQUIRED", "管理功能需要业务数据库"));
	}

	@Override
	public boolean isAdministrator(AuthenticatedIdentity identity) {
		return requireDslContext().fetchExists(requireDslContext().selectOne()
			.from(ONT_SUBJECT_ROLE)
			.join(ONT_ROLE)
			.on(ONT_ROLE.ID.eq(ONT_SUBJECT_ROLE.ROLE_ID))
			.where(ONT_ROLE.ENABLED.isTrue()
				.and(ONT_ROLE.CODE.eq("system_admin"))
				.and(ONT_SUBJECT_ROLE.ISSUER.eq(identity.issuer()))
				.and(ONT_SUBJECT_ROLE.SUBJECT.eq(identity.subject()))));
	}

	@Override
	public List<IdentityModel> findRoleMembers(String roleId) {
		List<IdentityModel> members = requireDslContext()
			.select(ONT_SUBJECT_ROLE.ISSUER, ONT_SUBJECT_ROLE.SUBJECT, ONT_IDENTITY.USERNAME, ONT_IDENTITY.DISPLAY_NAME)
			.from(ONT_SUBJECT_ROLE)
			.leftJoin(ONT_IDENTITY)
			.on(ONT_IDENTITY.ISSUER.eq(ONT_SUBJECT_ROLE.ISSUER).and(ONT_IDENTITY.SUBJECT.eq(ONT_SUBJECT_ROLE.SUBJECT)))
			.where(ONT_SUBJECT_ROLE.ROLE_ID.eq(parseUuid(roleId)))
			.orderBy(ONT_SUBJECT_ROLE.ISSUER, ONT_SUBJECT_ROLE.SUBJECT)
			.limit(1001)
			.fetch(r -> new IdentityModel(r.get(ONT_SUBJECT_ROLE.ISSUER), r.get(ONT_SUBJECT_ROLE.SUBJECT),
					r.get(ONT_IDENTITY.USERNAME) == null ? "" : r.get(ONT_IDENTITY.USERNAME),
					r.get(ONT_IDENTITY.DISPLAY_NAME) == null ? "" : r.get(ONT_IDENTITY.DISPLAY_NAME)));
		if (members.size() > 1000)
			throw new BusinessException(409, "MEMBER_LIMIT", "角色成员超过首期管理上限");
		return members;
	}

	@Override
	public boolean insertRoleMember(String roleId, String issuer, String subject) {
		return requireDslContext().insertInto(ONT_SUBJECT_ROLE)
			.set(ONT_SUBJECT_ROLE.ISSUER, issuer)
			.set(ONT_SUBJECT_ROLE.SUBJECT, subject)
			.set(ONT_SUBJECT_ROLE.ROLE_ID, parseUuid(roleId))
			.set(ONT_SUBJECT_ROLE.GRANTED_AT, OffsetDateTime.now())
			.onConflictDoNothing()
			.execute() > 0;
	}

	@Override
	public boolean deleteRoleMember(String roleId, String issuer, String subject) {
		return requireDslContext().deleteFrom(ONT_SUBJECT_ROLE)
			.where(ONT_SUBJECT_ROLE.ROLE_ID.eq(parseUuid(roleId))
				.and(ONT_SUBJECT_ROLE.ISSUER.eq(issuer))
				.and(ONT_SUBJECT_ROLE.SUBJECT.eq(subject)))
			.execute() > 0;
	}

	@Override
	public Set<String> findEffectiveRoleCodes(String issuer, String subject) {
		if (!hasDslContext() || issuer == null || subject == null)
			return Set.of();
		return new HashSet<>(requireDslContext().select(ONT_ROLE.CODE)
			.from(ONT_ROLE)
			.join(ONT_SUBJECT_ROLE)
			.on(ONT_SUBJECT_ROLE.ROLE_ID.eq(ONT_ROLE.ID))
			.where(ONT_ROLE.ENABLED.isTrue()
				.and(ONT_SUBJECT_ROLE.ISSUER.eq(issuer))
				.and(ONT_SUBJECT_ROLE.SUBJECT.eq(subject)))
			.fetch(ONT_ROLE.CODE));
	}

}
