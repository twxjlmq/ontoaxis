package io.ontoaxis.system.repository.impl;

import java.util.List;
import java.util.Optional;

import io.ontoaxis.platform.dto.RoleDataScopeDTO;
import io.ontoaxis.platform.repository.jooq.AbstractJooqRepository;
import io.ontoaxis.platform.security.identity.AuthenticatedIdentity;
import io.ontoaxis.platform.security.policy.DataScopeMode;
import io.ontoaxis.platform.web.BusinessException;
import io.ontoaxis.system.repository.RoleDataScopeRepository;
import org.jooq.DSLContext;

import static io.ontoaxis.system.jooq.Tables.ONT_PERMISSION;
import static io.ontoaxis.system.jooq.Tables.ONT_ROLE;
import static io.ontoaxis.system.jooq.Tables.ONT_ROLE_DATA_SCOPE;
import static io.ontoaxis.system.jooq.Tables.ONT_ROLE_PERMISSION;
import static io.ontoaxis.system.jooq.Tables.ONT_SUBJECT_ROLE;

/**
 * 以jOOQ保存范围定义；按操作关联角色，避免无关角色扩大数据范围。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public class JooqRoleDataScopeRepository extends AbstractJooqRepository implements RoleDataScopeRepository {

	/**
	 * 创建范围定义仓储。
	 * @param dslContext 业务数据库
	 */
	public JooqRoleDataScopeRepository(Optional<DSLContext> dslContext) {
		super(dslContext, () -> new BusinessException(503, "DATABASE_REQUIRED", "数据权限需要业务数据库"));
	}

	@Override
	public Optional<RoleDataScopeDTO> findByRoleId(String roleId) {
		return requireDslContext().selectFrom(ONT_ROLE_DATA_SCOPE)
			.where(ONT_ROLE_DATA_SCOPE.ROLE_ID.eq(parseUuid(roleId)))
			.fetchOptional(row -> new RoleDataScopeDTO(roleId, row.getIssuer(), DataScopeMode.valueOf(row.getMode()),
					row.getVersion()));
	}

	@Override
	public void saveRoleDataScope(RoleDataScopeDTO scope, long expectedVersion) {
		int changed;
		if (expectedVersion == 0) {
			changed = requireDslContext().insertInto(ONT_ROLE_DATA_SCOPE)
				.set(ONT_ROLE_DATA_SCOPE.ROLE_ID, parseUuid(scope.roleId()))
				.set(ONT_ROLE_DATA_SCOPE.ISSUER, scope.issuer())
				.set(ONT_ROLE_DATA_SCOPE.MODE, scope.mode().name())
				.set(ONT_ROLE_DATA_SCOPE.VERSION, 1L)
				.onConflictDoNothing()
				.execute();
		}
		else {
			changed = requireDslContext().update(ONT_ROLE_DATA_SCOPE)
				.set(ONT_ROLE_DATA_SCOPE.ISSUER, scope.issuer())
				.set(ONT_ROLE_DATA_SCOPE.MODE, scope.mode().name())
				.set(ONT_ROLE_DATA_SCOPE.VERSION, expectedVersion + 1)
				.where(ONT_ROLE_DATA_SCOPE.ROLE_ID.eq(parseUuid(scope.roleId()))
					.and(ONT_ROLE_DATA_SCOPE.VERSION.eq(expectedVersion)))
				.execute();
		}
		if (changed != 1)
			throw new BusinessException(409, "VERSION_CONFLICT", "数据权限已被修改，请刷新后重试");
	}

	@Override
	public List<RoleDataScopeDTO> findEffectiveScopes(AuthenticatedIdentity identity, String permissionCode) {
		var rows = requireDslContext()
			.select(ONT_ROLE.ID, ONT_ROLE.CODE, ONT_ROLE_DATA_SCOPE.ISSUER, ONT_ROLE_DATA_SCOPE.MODE,
					ONT_ROLE_DATA_SCOPE.VERSION)
			.from(ONT_SUBJECT_ROLE)
			.join(ONT_ROLE)
			.on(ONT_ROLE.ID.eq(ONT_SUBJECT_ROLE.ROLE_ID))
			.join(ONT_ROLE_PERMISSION)
			.on(ONT_ROLE_PERMISSION.ROLE_ID.eq(ONT_ROLE.ID))
			.join(ONT_PERMISSION)
			.on(ONT_PERMISSION.ID.eq(ONT_ROLE_PERMISSION.PERMISSION_ID))
			.leftJoin(ONT_ROLE_DATA_SCOPE)
			.on(ONT_ROLE_DATA_SCOPE.ROLE_ID.eq(ONT_ROLE.ID))
			.where(ONT_SUBJECT_ROLE.ISSUER.eq(identity.issuer())
				.and(ONT_SUBJECT_ROLE.SUBJECT.eq(identity.subject()))
				.and(ONT_ROLE.ENABLED.isTrue())
				.and(ONT_PERMISSION.ENABLED.isTrue())
				.and(ONT_PERMISSION.CODE.eq(permissionCode)))
			.limit(501)
			.fetch();
		if (rows.size() > 500)
			throw new BusinessException(503, "DATA_SCOPE_LIMIT", "有效角色数量超出数据权限计算上限");
		return rows.map(row -> new RoleDataScopeDTO(row.get(ONT_ROLE.ID).toString(),
				row.get(ONT_ROLE_DATA_SCOPE.ISSUER) == null ? identity.issuer() : row.get(ONT_ROLE_DATA_SCOPE.ISSUER),
				row.get(ONT_ROLE_DATA_SCOPE.MODE) == null
						? ("system_admin".equals(row.get(ONT_ROLE.CODE)) ? DataScopeMode.ALL : DataScopeMode.SELF)
						: DataScopeMode.valueOf(row.get(ONT_ROLE_DATA_SCOPE.MODE)),
				row.get(ONT_ROLE_DATA_SCOPE.VERSION) == null ? 0 : row.get(ONT_ROLE_DATA_SCOPE.VERSION)));
	}

}
