package io.ontoaxis.system.repository;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;

import org.jooq.DSLContext;

import static io.ontoaxis.system.jooq.Tables.SYSTEM_INITIALIZATION_STATE;

/**
 * 使用系统模块生成表锁定和更新唯一的初始化状态行。
 *
 * <p>
 * 状态行仅由迁移创建，丢失时不补种，防止已初始化系统因数据异常重新授权。
 * </p>
 *
 * @author 乌草坡
 * @since 0.1.0-SNAPSHOT
 */
public class JooqSystemInitializationRepository implements SystemInitializationRepository {

	private final DSLContext dslContext;

	/**
	 * 创建系统初始化状态持久层。
	 * @param dslContext 参与 Spring 数据源事务的 jOOQ 上下文
	 */
	public JooqSystemInitializationRepository(DSLContext dslContext) {
		this.dslContext = dslContext;
	}

	@Override
	public boolean lockAndIsInitialized() {
		Boolean initialized = this.dslContext.select(SYSTEM_INITIALIZATION_STATE.INITIALIZED)
			.from(SYSTEM_INITIALIZATION_STATE)
			.where(SYSTEM_INITIALIZATION_STATE.ID.eq((short) 1))
			.forUpdate()
			.fetchOne(SYSTEM_INITIALIZATION_STATE.INITIALIZED);
		if (initialized == null) {
			throw new IllegalStateException("系统初始化状态行缺失，拒绝重新初始化；请检查数据库完整性");
		}
		return initialized;
	}

	@Override
	public void markInitialized() {
		int updated = this.dslContext.update(SYSTEM_INITIALIZATION_STATE)
			.set(SYSTEM_INITIALIZATION_STATE.INITIALIZED, true)
			.set(SYSTEM_INITIALIZATION_STATE.COMPLETED_AT, OffsetDateTime.now(ZoneOffset.UTC))
			.where(SYSTEM_INITIALIZATION_STATE.ID.eq((short) 1).and(SYSTEM_INITIALIZATION_STATE.INITIALIZED.isFalse()))
			.execute();
		if (updated != 1) {
			throw new IllegalStateException("系统初始化状态未按预期完成");
		}
	}

}
