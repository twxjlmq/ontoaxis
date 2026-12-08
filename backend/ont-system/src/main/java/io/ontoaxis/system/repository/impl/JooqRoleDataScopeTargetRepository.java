package io.ontoaxis.system.repository.impl;

import java.util.ArrayList;
import java.util.Optional;

import io.ontoaxis.platform.dto.RoleDataScopeTargetsDTO;
import io.ontoaxis.platform.repository.jooq.AbstractJooqRepository;
import io.ontoaxis.platform.security.identity.DirectoryDepartment;
import io.ontoaxis.platform.security.identity.DirectoryUser;
import io.ontoaxis.platform.web.BusinessException;
import io.ontoaxis.system.repository.RoleDataScopeTargetRepository;
import org.jooq.DSLContext;

import static io.ontoaxis.system.jooq.Tables.ONT_ROLE_DATA_SCOPE_TARGET;

/**
 * 保存角色范围目标及配置时显示快照，不把快照当作身份平台目录。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public class JooqRoleDataScopeTargetRepository extends AbstractJooqRepository implements RoleDataScopeTargetRepository {

	/**
	 * 创建范围目标仓储。
	 * @param dslContext 业务数据库
	 */
	public JooqRoleDataScopeTargetRepository(Optional<DSLContext> dslContext) {
		super(dslContext, () -> new BusinessException(503, "DATABASE_REQUIRED", "数据权限需要业务数据库"));
	}

	@Override
	public RoleDataScopeTargetsDTO findTargets(String roleId) {
		var rows = requireDslContext().selectFrom(ONT_ROLE_DATA_SCOPE_TARGET)
			.where(ONT_ROLE_DATA_SCOPE_TARGET.ROLE_ID.eq(parseUuid(roleId)))
			.orderBy(ONT_ROLE_DATA_SCOPE_TARGET.TARGET_TYPE, ONT_ROLE_DATA_SCOPE_TARGET.TARGET_ID)
			.limit(201)
			.fetch();
		if (rows.size() > 200)
			throw new BusinessException(503, "DATA_SCOPE_LIMIT", "自定义范围目标过多");
		var users = new ArrayList<DirectoryUser>();
		var departments = new ArrayList<DirectoryDepartment>();
		for (var row : rows) {
			if ("USER".equals(row.getTargetType()))
				users.add(new DirectoryUser(row.getTargetId(), row.getUsername(), row.getDisplayName(),
						row.getEnabled()));
			else
				departments.add(new DirectoryDepartment(row.getTargetId(), row.getParentId(), row.getDisplayName(),
						row.getPath(), row.getHasChildren()));
		}
		return new RoleDataScopeTargetsDTO(users, departments);
	}

	@Override
	public void replaceTargets(String roleId, RoleDataScopeTargetsDTO targets) {
		requireDslContext().deleteFrom(ONT_ROLE_DATA_SCOPE_TARGET)
			.where(ONT_ROLE_DATA_SCOPE_TARGET.ROLE_ID.eq(parseUuid(roleId)))
			.execute();
		for (var user : targets.users())
			requireDslContext().insertInto(ONT_ROLE_DATA_SCOPE_TARGET)
				.set(ONT_ROLE_DATA_SCOPE_TARGET.ROLE_ID, parseUuid(roleId))
				.set(ONT_ROLE_DATA_SCOPE_TARGET.TARGET_TYPE, "USER")
				.set(ONT_ROLE_DATA_SCOPE_TARGET.TARGET_ID, user.id())
				.set(ONT_ROLE_DATA_SCOPE_TARGET.USERNAME, user.username())
				.set(ONT_ROLE_DATA_SCOPE_TARGET.DISPLAY_NAME, user.displayName())
				.set(ONT_ROLE_DATA_SCOPE_TARGET.ENABLED, user.enabled())
				.execute();
		for (var department : targets.departments())
			requireDslContext().insertInto(ONT_ROLE_DATA_SCOPE_TARGET)
				.set(ONT_ROLE_DATA_SCOPE_TARGET.ROLE_ID, parseUuid(roleId))
				.set(ONT_ROLE_DATA_SCOPE_TARGET.TARGET_TYPE, "DEPARTMENT")
				.set(ONT_ROLE_DATA_SCOPE_TARGET.TARGET_ID, department.id())
				.set(ONT_ROLE_DATA_SCOPE_TARGET.DISPLAY_NAME, department.name())
				.set(ONT_ROLE_DATA_SCOPE_TARGET.PARENT_ID, department.parentId())
				.set(ONT_ROLE_DATA_SCOPE_TARGET.PATH, department.path())
				.set(ONT_ROLE_DATA_SCOPE_TARGET.HAS_CHILDREN, department.hasChildren())
				.execute();
	}

}
