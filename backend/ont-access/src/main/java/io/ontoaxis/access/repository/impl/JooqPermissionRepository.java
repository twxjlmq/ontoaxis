package io.ontoaxis.access.repository.impl;

import java.util.List;
import java.util.Optional;

import io.ontoaxis.access.repository.PermissionRepository;
import io.ontoaxis.platform.capability.PermissionDefinition;
import io.ontoaxis.platform.persistence.jooq.AbstractJooqRepository;
import io.ontoaxis.platform.web.BusinessException;
import org.jooq.DSLContext;

import static io.ontoaxis.access.jooq.Tables.ONT_PERMISSION;

/**
 * 通过生成表定义保存权限元数据，不修改角色授权关系。
 *
 * @see AbstractJooqRepository
 * @author 乌草坡
 * @since 0.1.0
 */
public class JooqPermissionRepository extends AbstractJooqRepository implements PermissionRepository {

	/**
	 * 创建权限持久层。
	 * @param dslContext 可缺省业务数据源
	 */
	public JooqPermissionRepository(Optional<DSLContext> dslContext) {
		super(dslContext, () -> new BusinessException(403, "DATABASE_REQUIRED", "管理功能需要业务数据库"));
	}

	@Override
	public List<String> findEnabledPermissionCodes(List<String> codes) {
		return requireDslContext().select(ONT_PERMISSION.CODE)
			.from(ONT_PERMISSION)
			.where(ONT_PERMISSION.ENABLED.isTrue().and(ONT_PERMISSION.CODE.in(codes)))
			.fetch(ONT_PERMISSION.CODE);
	}

	@Override
	public void synchronizePermissionDefinitions(List<PermissionDefinition> definitions) {
		for (PermissionDefinition definition : definitions)
			requireDslContext().insertInto(ONT_PERMISSION)
				.set(ONT_PERMISSION.CODE, definition.code())
				.set(ONT_PERMISSION.NAME, definition.name())
				.onConflict(ONT_PERMISSION.CODE)
				.doUpdate()
				.set(ONT_PERMISSION.NAME, definition.name())
				.execute();
	}

}
