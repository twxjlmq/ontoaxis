package io.ontoaxis.system.repository.impl;

import java.util.Optional;

import io.ontoaxis.platform.repository.jooq.AbstractJooqRepository;
import io.ontoaxis.platform.web.AccessPage;
import io.ontoaxis.platform.web.BusinessException;
import io.ontoaxis.system.model.RoleModel;
import io.ontoaxis.system.repository.RoleRepository;
import org.jooq.Condition;
import org.jooq.DSLContext;
import org.jooq.Record;

import static io.ontoaxis.system.jooq.Tables.ONT_ROLE;

/**
 * 保存角色定义、业务编码及并发版本。
 *
 * @see AbstractJooqRepository
 * @author 乌草坡
 * @since 0.1.0
 */
public class JooqRoleRepository extends AbstractJooqRepository implements RoleRepository {

	/**
	 * 创建角色定义仓储。
	 * @param dslContext 可缺省的业务数据源
	 */
	public JooqRoleRepository(Optional<DSLContext> dslContext) {
		super(dslContext, () -> new BusinessException(403, "DATABASE_REQUIRED", "管理功能需要业务数据库"));
	}

	@Override
	public RoleModel getRoleById(String roleId) {
		Record row = requireDslContext().selectFrom(ONT_ROLE).where(ONT_ROLE.ID.eq(parseUuid(roleId))).fetchOne();
		if (row == null)
			throw new BusinessException(404, "ROLE_NOT_FOUND", "角色不存在");
		return mapRole(row);
	}

	@Override
	public RoleModel getRoleByIdForUpdate(String roleId) {
		Record row = requireDslContext().selectFrom(ONT_ROLE)
			.where(ONT_ROLE.ID.eq(parseUuid(roleId)))
			.forUpdate()
			.fetchOne();
		if (row == null) {
			throw new BusinessException(404, "ROLE_NOT_FOUND", "角色不存在");
		}
		return mapRole(row);
	}

	/**
	 * 转换数据库角色记录为公开投影。
	 * @param row 数据库记录
	 * @return 角色及版本
	 */
	private RoleModel mapRole(Record row) {
		return new RoleModel(row.get(ONT_ROLE.ID).toString(), row.get(ONT_ROLE.CODE), row.get(ONT_ROLE.NAME),
				row.get(ONT_ROLE.ENABLED), row.get(ONT_ROLE.BUILTIN), row.get(ONT_ROLE.VERSION));
	}

	@Override
	public AccessPage<RoleModel> findRoles(String q, int page, int size) {
		Condition condition = ONT_ROLE.CODE.containsIgnoreCase(q).or(ONT_ROLE.NAME.containsIgnoreCase(q));
		return new AccessPage<>(requireDslContext().selectFrom(ONT_ROLE)
			.where(condition)
			.orderBy(ONT_ROLE.CODE)
			.limit(size)
			.offset((page - 1) * size)
			.fetch(this::mapRole), requireDslContext().fetchCount(ONT_ROLE, condition));
	}

	@Override
	public RoleModel insertRole(String code, String name, boolean enabled) {
		if (requireDslContext().insertInto(ONT_ROLE)
			.set(ONT_ROLE.CODE, code)
			.set(ONT_ROLE.NAME, name)
			.set(ONT_ROLE.ENABLED, enabled)
			.onConflictDoNothing()
			.execute() == 0)
			throw new BusinessException(409, "ROLE_EXISTS", "角色编码已存在");
		return getRoleById(requireDslContext().select(ONT_ROLE.ID)
			.from(ONT_ROLE)
			.where(ONT_ROLE.CODE.eq(code))
			.fetchOne(ONT_ROLE.ID)
			.toString());
	}

	@Override
	public void updateRole(String roleId, String name, boolean enabled, long version) {
		assertSingleRoleChanged(requireDslContext().update(ONT_ROLE)
			.set(ONT_ROLE.NAME, name)
			.set(ONT_ROLE.ENABLED, enabled)
			.set(ONT_ROLE.VERSION, ONT_ROLE.VERSION.plus(1L))
			.where(ONT_ROLE.ID.eq(parseUuid(roleId)).and(ONT_ROLE.VERSION.eq(version)))
			.execute());
	}

	@Override
	public void incrementRoleVersion(String roleId, long version) {
		assertSingleRoleChanged(requireDslContext().update(ONT_ROLE)
			.set(ONT_ROLE.VERSION, ONT_ROLE.VERSION.plus(1L))
			.where(ONT_ROLE.ID.eq(parseUuid(roleId)).and(ONT_ROLE.VERSION.eq(version)))
			.execute());
	}

	/**
	 * 校验角色条件写入只影响一行。
	 * @param rows 影响行数
	 */
	private void assertSingleRoleChanged(int rows) {
		if (rows != 1)
			throw new BusinessException(409, "VERSION_CONFLICT", "角色已被修改，请刷新");
	}

	@Override
	public void deleteRole(String roleId) {
		assertSingleRoleChanged(
				requireDslContext().deleteFrom(ONT_ROLE).where(ONT_ROLE.ID.eq(parseUuid(roleId))).execute());
	}

	@Override
	public Optional<RoleModel> findRoleByCode(String code) {
		return requireDslContext().selectFrom(ONT_ROLE).where(ONT_ROLE.CODE.eq(code)).fetchOptional(this::mapRole);
	}

}
