package io.ontoaxis.access.repository;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;

import org.jooq.DSLContext;

import static io.ontoaxis.access.jooq.Tables.ACCESS_ROLE;
import static io.ontoaxis.access.jooq.Tables.ACCESS_PERMISSION;
import static io.ontoaxis.access.jooq.Tables.ACCESS_SUBJECT_ROLE;
import static io.ontoaxis.access.jooq.Tables.ACCESS_ROLE_PERMISSION;
import static io.ontoaxis.access.jooq.Tables.ACCESS_SECURITY_AUDIT_EVENT;

/**
 * 使用统一角色表、身份角色表和角色权限表查询授权并保存关联审计。
 *
 * <p>
 * 角色和权限停用即时影响查询，不给予管理员隐式通配权限。 角色行共享锁防止赋权过程中被停用；新关联和审计同事务，重复赋权不重复审计。
 * 免数据库调试模式只返回无授权，实际数据库异常向上传播。
 * </p>
 *
 * @author 乌草坡
 * @since 0.1.0-SNAPSHOT
 */
public class JooqRoleRepository implements RoleRepository {

	private final Optional<DSLContext> dslContext;

	/**
	 * 创建授权持久层。
	 * @param dslContext 标准数据源上下文，仅免数据库调试时允许缺省
	 */
	public JooqRoleRepository(Optional<DSLContext> dslContext) {
		this.dslContext = dslContext;
	}

	@Override
	public boolean hasAnyRole(String issuer, String subject) {
		if (this.dslContext.isEmpty() || issuer == null || subject == null) {
			return false;
		}
		DSLContext context = this.dslContext.get();
		return context.fetchExists(context.selectOne()
			.from(ACCESS_SUBJECT_ROLE)
			.join(ACCESS_ROLE)
			.on(ACCESS_ROLE.CODE.eq(ACCESS_SUBJECT_ROLE.ROLE_CODE))
			.where(ACCESS_SUBJECT_ROLE.ISSUER.eq(issuer)
				.and(ACCESS_SUBJECT_ROLE.SUBJECT.eq(subject))
				.and(ACCESS_ROLE.ENABLED.isTrue())));
	}

	@Override
	public boolean hasRole(String issuer, String subject, String roleCode) {
		if (this.dslContext.isEmpty() || issuer == null || subject == null || roleCode == null) {
			return false;
		}
		DSLContext context = this.dslContext.get();
		return context.fetchExists(context.selectOne()
			.from(ACCESS_SUBJECT_ROLE)
			.join(ACCESS_ROLE)
			.on(ACCESS_ROLE.CODE.eq(ACCESS_SUBJECT_ROLE.ROLE_CODE))
			.where(ACCESS_SUBJECT_ROLE.ISSUER.eq(issuer)
				.and(ACCESS_SUBJECT_ROLE.SUBJECT.eq(subject))
				.and(ACCESS_ROLE.CODE.eq(roleCode))
				.and(ACCESS_ROLE.ENABLED.isTrue())));
	}

	@Override
	public boolean hasPermission(String issuer, String subject, String permissionCode) {
		if (this.dslContext.isEmpty() || issuer == null || subject == null || permissionCode == null) {
			return false;
		}
		DSLContext context = this.dslContext.get();
		return context.fetchExists(context.selectOne()
			.from(ACCESS_SUBJECT_ROLE)
			.join(ACCESS_ROLE)
			.on(ACCESS_ROLE.CODE.eq(ACCESS_SUBJECT_ROLE.ROLE_CODE))
			.join(ACCESS_ROLE_PERMISSION)
			.on(ACCESS_ROLE_PERMISSION.ROLE_CODE.eq(ACCESS_ROLE.CODE))
			.join(ACCESS_PERMISSION)
			.on(ACCESS_PERMISSION.CODE.eq(ACCESS_ROLE_PERMISSION.PERMISSION_CODE))
			.where(ACCESS_SUBJECT_ROLE.ISSUER.eq(issuer)
				.and(ACCESS_SUBJECT_ROLE.SUBJECT.eq(subject))
				.and(ACCESS_ROLE.ENABLED.isTrue())
				.and(ACCESS_PERMISSION.ENABLED.isTrue())
				.and(ACCESS_PERMISSION.CODE.eq(permissionCode))));
	}

	@Override
	public void assignRole(String issuer, String subject, String roleCode) {
		if (issuer == null || issuer.isBlank() || subject == null || subject.isBlank() || roleCode == null
				|| roleCode.isBlank()) {
			throw new IllegalArgumentException("角色关联必须提供稳定身份和角色编码");
		}
		DSLContext context = this.dslContext.orElseThrow(() -> new IllegalStateException("角色授权必须连接业务 PostgreSQL"));
		Boolean enabled = context.select(ACCESS_ROLE.ENABLED)
			.from(ACCESS_ROLE)
			.where(ACCESS_ROLE.CODE.eq(roleCode))
			.forShare()
			.fetchOne(ACCESS_ROLE.ENABLED);
		if (!Boolean.TRUE.equals(enabled)) {
			throw new IllegalArgumentException("角色不存在或已停用");
		}
		OffsetDateTime now = OffsetDateTime.now(ZoneOffset.UTC);
		int inserted = context.insertInto(ACCESS_SUBJECT_ROLE)
			.set(ACCESS_SUBJECT_ROLE.ISSUER, issuer)
			.set(ACCESS_SUBJECT_ROLE.SUBJECT, subject)
			.set(ACCESS_SUBJECT_ROLE.ROLE_CODE, roleCode)
			.set(ACCESS_SUBJECT_ROLE.GRANTED_AT, now)
			.onConflictDoNothing()
			.execute();
		if (inserted == 0) {
			return;
		}
		context.insertInto(ACCESS_SECURITY_AUDIT_EVENT)
			.set(ACCESS_SECURITY_AUDIT_EVENT.ID, UUID.randomUUID())
			.set(ACCESS_SECURITY_AUDIT_EVENT.EVENT_TYPE, "ROLE_ASSIGNED")
			.set(ACCESS_SECURITY_AUDIT_EVENT.ISSUER, issuer)
			.set(ACCESS_SECURITY_AUDIT_EVENT.SUBJECT, subject)
			.set(ACCESS_SECURITY_AUDIT_EVENT.ROLE_CODE, roleCode)
			.set(ACCESS_SECURITY_AUDIT_EVENT.OCCURRED_AT, now)
			.execute();
	}

}
