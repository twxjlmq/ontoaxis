package io.ontoaxis.access.repository.impl;

import java.util.Optional;

import io.ontoaxis.access.repository.AuthorizationWriteLock;
import io.ontoaxis.platform.persistence.jooq.AbstractJooqRepository;
import io.ontoaxis.platform.web.BusinessException;
import org.jooq.DSLContext;

/**
 * 协调授权变更和业务写入的事务锁。
 *
 * @see AbstractJooqRepository
 * @author 乌草坡
 * @since 0.1.0
 */
public class JooqAuthorizationWriteLock extends AbstractJooqRepository implements AuthorizationWriteLock {

	/**
	 * 创建持久化设施。
	 * @param dslContext 可缺省业务数据源
	 */
	public JooqAuthorizationWriteLock(Optional<DSLContext> dslContext) {
		super(dslContext, () -> new BusinessException(403, "DATABASE_REQUIRED", "管理功能需要业务数据库"));
	}

	@Override
	public boolean hasDataSource() {
		return hasDslContext();
	}

	@Override
	public void acquireAuthorizationWriteLock() {
		requireDslContext().fetch("select pg_advisory_xact_lock(71012026)");
	}

}
