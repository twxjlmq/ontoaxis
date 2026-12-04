package io.ontoaxis.access.repository;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;

import org.jooq.DSLContext;

import static io.ontoaxis.access.jooq.Tables.ADMINISTRATOR_GRANT;
import static io.ontoaxis.access.jooq.Tables.SECURITY_AUDIT_EVENT;

/**
 * 使用访问模块生成的 jOOQ 表对象保存管理员授权及成功审计。
 *
 * <p>
 * SQL 加入 Spring 管理的共享数据源事务。免数据库模式只能返回无授权， 不能写入或用内存替代持久化；实际数据库错误向上传播，默认拒绝。
 * </p>
 *
 * @author 乌草坡
 * @since 0.1.0-SNAPSHOT
 */
public class JooqAdministratorRepository implements AdministratorRepository {

	private final Optional<DSLContext> dslContext;

	/**
	 * 创建访问持久层。
	 * @param dslContext 标准数据源生成的 DSLContext；仅免数据库登录模式允许缺省
	 */
	public JooqAdministratorRepository(Optional<DSLContext> dslContext) {
		this.dslContext = dslContext;
	}

	@Override
	public boolean exists(String issuer, String subject) {
		if (this.dslContext.isEmpty() || issuer == null || subject == null) {
			return false;
		}
		return this.dslContext.get()
			.fetchExists(this.dslContext.get()
				.selectOne()
				.from(ADMINISTRATOR_GRANT)
				.where(ADMINISTRATOR_GRANT.ISSUER.eq(issuer).and(ADMINISTRATOR_GRANT.SUBJECT.eq(subject))));
	}

	@Override
	public void insertInitialGrant(String issuer, String subject) {
		DSLContext context = this.dslContext.orElseThrow(() -> new IllegalStateException("首次初始化必须连接业务 PostgreSQL"));
		OffsetDateTime now = OffsetDateTime.now(ZoneOffset.UTC);
		context.insertInto(ADMINISTRATOR_GRANT)
			.set(ADMINISTRATOR_GRANT.ISSUER, issuer)
			.set(ADMINISTRATOR_GRANT.SUBJECT, subject)
			.set(ADMINISTRATOR_GRANT.GRANTED_AT, now)
			.execute();
		context.insertInto(SECURITY_AUDIT_EVENT)
			.set(SECURITY_AUDIT_EVENT.ID, UUID.randomUUID())
			.set(SECURITY_AUDIT_EVENT.EVENT_TYPE, "INITIAL_ADMINISTRATOR_GRANTED")
			.set(SECURITY_AUDIT_EVENT.ISSUER, issuer)
			.set(SECURITY_AUDIT_EVENT.SUBJECT, subject)
			.set(SECURITY_AUDIT_EVENT.OCCURRED_AT, now)
			.execute();
	}

}
