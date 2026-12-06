package io.ontoaxis.access.repository.impl;

import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import io.ontoaxis.access.repository.RolePermissionRepository;
import io.ontoaxis.platform.persistence.jooq.AbstractJooqRepository;
import io.ontoaxis.platform.security.identity.AuthenticatedIdentity;
import io.ontoaxis.platform.web.BusinessException;
import org.jooq.DSLContext;

import static io.ontoaxis.access.jooq.Tables.ONT_PERMISSION;
import static io.ontoaxis.access.jooq.Tables.ONT_ROLE;
import static io.ontoaxis.access.jooq.Tables.ONT_ROLE_PERMISSION;
import static io.ontoaxis.access.jooq.Tables.ONT_SUBJECT_ROLE;

/**
 * 保存角色权限关联并查询有效权限。
 *
 * @see AbstractJooqRepository
 * @author 乌草坡
 * @since 0.1.0
 */
public class JooqRolePermissionRepository extends AbstractJooqRepository implements RolePermissionRepository {

	/**
	 * 创建持久化设施。
	 * @param dslContext 可缺省业务数据源
	 */
	public JooqRolePermissionRepository(Optional<DSLContext> dslContext) {
		super(dslContext, () -> new BusinessException(403, "DATABASE_REQUIRED", "管理功能需要业务数据库"));
	}

	@Override
	public Set<String> findEffectivePermissionCodes(AuthenticatedIdentity identity) {
		if (!hasDslContext())
			return Set.of();
		return new HashSet<>(requireDslContext().selectDistinct(ONT_PERMISSION.CODE)
			.from(ONT_PERMISSION)
			.join(ONT_ROLE_PERMISSION)
			.on(ONT_ROLE_PERMISSION.PERMISSION_ID.eq(ONT_PERMISSION.ID))
			.join(ONT_ROLE)
			.on(ONT_ROLE.ID.eq(ONT_ROLE_PERMISSION.ROLE_ID))
			.join(ONT_SUBJECT_ROLE)
			.on(ONT_SUBJECT_ROLE.ROLE_ID.eq(ONT_ROLE.ID))
			.where(ONT_PERMISSION.ENABLED.isTrue()
				.and(ONT_ROLE.ENABLED.isTrue())
				.and(ONT_SUBJECT_ROLE.ISSUER.eq(identity.issuer()))
				.and(ONT_SUBJECT_ROLE.SUBJECT.eq(identity.subject())))
			.fetch(ONT_PERMISSION.CODE));
	}

	@Override
	public List<String> findRolePermissionCodes(String roleId) {
		return requireDslContext().select(ONT_PERMISSION.CODE)
			.from(ONT_ROLE_PERMISSION)
			.join(ONT_PERMISSION)
			.on(ONT_PERMISSION.ID.eq(ONT_ROLE_PERMISSION.PERMISSION_ID))
			.where(ONT_ROLE_PERMISSION.ROLE_ID.eq(parseUuid(roleId)))
			.orderBy(ONT_PERMISSION.CODE)
			.fetch(ONT_PERMISSION.CODE);
	}

	@Override
	public void replaceRolePermissions(String roleId, Set<String> permissions) {
		requireDslContext().deleteFrom(ONT_ROLE_PERMISSION)
			.where(ONT_ROLE_PERMISSION.ROLE_ID.eq(parseUuid(roleId)))
			.execute();
		for (String permission : permissions)
			requireDslContext().insertInto(ONT_ROLE_PERMISSION)
				.set(ONT_ROLE_PERMISSION.ROLE_ID, parseUuid(roleId))
				.set(ONT_ROLE_PERMISSION.PERMISSION_ID,
						requireDslContext().select(ONT_PERMISSION.ID)
							.from(ONT_PERMISSION)
							.where(ONT_PERMISSION.CODE.eq(permission))
							.fetchOne(ONT_PERMISSION.ID))
				.execute();
	}

	@Override
	public void grantPermissions(String roleId, Set<String> permissions) {
		if (permissions.isEmpty())
			return;
		requireDslContext()
			.insertInto(ONT_ROLE_PERMISSION, ONT_ROLE_PERMISSION.ROLE_ID, ONT_ROLE_PERMISSION.PERMISSION_ID)
			.select(requireDslContext().select(org.jooq.impl.DSL.val(parseUuid(roleId)), ONT_PERMISSION.ID)
				.from(ONT_PERMISSION)
				.where(ONT_PERMISSION.CODE.in(permissions)))
			.onConflictDoNothing()
			.execute();
	}

	@Override
	public void revokePermissions(String roleId, Set<String> permissions) {
		if (permissions.isEmpty())
			return;
		requireDslContext().deleteFrom(ONT_ROLE_PERMISSION)
			.where(ONT_ROLE_PERMISSION.ROLE_ID.eq(parseUuid(roleId))
				.and(ONT_ROLE_PERMISSION.PERMISSION_ID.in(requireDslContext().select(ONT_PERMISSION.ID)
					.from(ONT_PERMISSION)
					.where(ONT_PERMISSION.CODE.in(permissions)))))
			.execute();
	}

}
