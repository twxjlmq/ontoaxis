package io.ontoaxis.access.repository;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.HashSet;
import java.util.UUID;
import java.time.OffsetDateTime;
import io.ontoaxis.access.service.RoleView;
import io.ontoaxis.access.service.IdentityView;
import io.ontoaxis.access.service.AccessPage;
import io.ontoaxis.platform.security.identity.AuthenticatedIdentity;
import io.ontoaxis.platform.capability.PermissionDefinition;
import io.ontoaxis.platform.web.BusinessException;
import org.jooq.DSLContext;
import org.jooq.Record;
import org.jooq.Condition;
import static io.ontoaxis.access.jooq.Tables.ACCESS_ROLE;
import static io.ontoaxis.access.jooq.Tables.ACCESS_PERMISSION;
import static io.ontoaxis.access.jooq.Tables.ACCESS_ROLE_PERMISSION;
import static io.ontoaxis.access.jooq.Tables.ACCESS_SUBJECT_ROLE;
import static io.ontoaxis.access.jooq.Tables.ACCESS_IDENTITY;
import static io.ontoaxis.access.jooq.Tables.ACCESS_MANAGEMENT_AUDIT;

/**
 * 使用生成的表定义保存角色管理与审计，并提供事务级授权串行锁。
 *
 * @author 乌草坡
 * @since 0.1.0-SNAPSHOT
 */
public class JooqAccessManagementRepository implements AccessManagementRepository {

	private final Optional<DSLContext> dslContext;

	/**
	 * 创建持久层。
	 * @param dslContext 可缺省的业务数据库
	 */
	public JooqAccessManagementRepository(Optional<DSLContext> dslContext) {
		this.dslContext = dslContext;
	}

	/**
	 * 获取可用数据库。
	 * @return 数据库上下文
	 */
	private DSLContext db() {
		return this.dslContext.orElseThrow(() -> new BusinessException(403, "DATABASE_REQUIRED", "管理功能需要业务数据库"));
	}

	/**
	 * 查询数据库可用性。
	 * @return 是否装配数据库
	 */
	@Override
	public boolean available() {
		return this.dslContext.isPresent();
	}

	/**
	 * 获取固定事务锁，所有权限写入与业务写入使用相同顺序。
	 */
	@Override
	public void lock() {
		db().fetch("select pg_advisory_xact_lock(71012026)");
	}

	/**
	 * 查询稳定身份当前有效权限。
	 * @param identity 可信身份
	 * @return 权限集合
	 */
	@Override
	public Set<String> permissions(AuthenticatedIdentity identity) {
		if (!available())
			return Set.of();
		return new HashSet<>(db().selectDistinct(ACCESS_PERMISSION.CODE)
			.from(ACCESS_PERMISSION)
			.join(ACCESS_ROLE_PERMISSION)
			.on(ACCESS_ROLE_PERMISSION.PERMISSION_CODE.eq(ACCESS_PERMISSION.CODE))
			.join(ACCESS_ROLE)
			.on(ACCESS_ROLE.CODE.eq(ACCESS_ROLE_PERMISSION.ROLE_CODE))
			.join(ACCESS_SUBJECT_ROLE)
			.on(ACCESS_SUBJECT_ROLE.ROLE_CODE.eq(ACCESS_ROLE.CODE))
			.where(ACCESS_PERMISSION.ENABLED.isTrue()
				.and(ACCESS_ROLE.ENABLED.isTrue())
				.and(ACCESS_SUBJECT_ROLE.ISSUER.eq(identity.issuer()))
				.and(ACCESS_SUBJECT_ROLE.SUBJECT.eq(identity.subject())))
			.fetch(ACCESS_PERMISSION.CODE));
	}

	/**
	 * 查询管理员关系。
	 * @param identity 可信身份
	 * @return 是否管理员
	 */
	@Override
	public boolean administrator(AuthenticatedIdentity identity) {
		return db().fetchExists(db().selectOne()
			.from(ACCESS_SUBJECT_ROLE)
			.join(ACCESS_ROLE)
			.on(ACCESS_ROLE.CODE.eq(ACCESS_SUBJECT_ROLE.ROLE_CODE))
			.where(ACCESS_ROLE.ENABLED.isTrue()
				.and(ACCESS_ROLE.CODE.eq("system_admin"))
				.and(ACCESS_SUBJECT_ROLE.ISSUER.eq(identity.issuer()))
				.and(ACCESS_SUBJECT_ROLE.SUBJECT.eq(identity.subject()))));
	}

	/**
	 * 查询角色。
	 * @param code 角色编码
	 * @return 角色投影
	 */
	@Override
	public RoleView role(String code) {
		Record row = db().selectFrom(ACCESS_ROLE).where(ACCESS_ROLE.CODE.eq(code)).fetchOne();
		if (row == null)
			throw new BusinessException(404, "ROLE_NOT_FOUND", "角色不存在");
		return role(row);
	}

	/**
	 * 转换角色投影。
	 * @param row 数据记录
	 * @return 角色投影
	 */
	private RoleView role(Record row) {
		return new RoleView(row.get(ACCESS_ROLE.CODE), row.get(ACCESS_ROLE.NAME), row.get(ACCESS_ROLE.ENABLED),
				row.get(ACCESS_ROLE.BUILTIN), row.get(ACCESS_ROLE.VERSION));
	}

	/**
	 * 分页查询角色。
	 * @param q 搜索词
	 * @param page 页码
	 * @param size 页大小
	 * @return 分页结果
	 */
	@Override
	public AccessPage<RoleView> roles(String q, int page, int size) {
		Condition condition = ACCESS_ROLE.CODE.containsIgnoreCase(q).or(ACCESS_ROLE.NAME.containsIgnoreCase(q));
		return new AccessPage<>(db().selectFrom(ACCESS_ROLE)
			.where(condition)
			.orderBy(ACCESS_ROLE.CODE)
			.limit(size)
			.offset((page - 1) * size)
			.fetch(this::role), db().fetchCount(ACCESS_ROLE, condition));
	}

	/**
	 * 创建普通角色。
	 * @param code 编码
	 * @param name 名称
	 * @param enabled 是否启用
	 * @return 新角色
	 */
	@Override
	public RoleView create(String code, String name, boolean enabled) {
		if (db().insertInto(ACCESS_ROLE)
			.set(ACCESS_ROLE.CODE, code)
			.set(ACCESS_ROLE.NAME, name)
			.set(ACCESS_ROLE.ENABLED, enabled)
			.onConflictDoNothing()
			.execute() == 0)
			throw new BusinessException(409, "ROLE_EXISTS", "角色编码已存在");
		return role(code);
	}

	/**
	 * 更新角色并推进版本。
	 * @param code 编码
	 * @param name 名称
	 * @param enabled 状态
	 * @param version 预期版本
	 */
	@Override
	public void update(String code, String name, boolean enabled, long version) {
		changed(db().update(ACCESS_ROLE)
			.set(ACCESS_ROLE.NAME, name)
			.set(ACCESS_ROLE.ENABLED, enabled)
			.set(ACCESS_ROLE.VERSION, ACCESS_ROLE.VERSION.plus(1L))
			.where(ACCESS_ROLE.CODE.eq(code).and(ACCESS_ROLE.VERSION.eq(version)))
			.execute());
	}

	/**
	 * 推进聚合版本。
	 * @param code 编码
	 * @param version 预期版本
	 */
	@Override
	public void bump(String code, long version) {
		changed(db().update(ACCESS_ROLE)
			.set(ACCESS_ROLE.VERSION, ACCESS_ROLE.VERSION.plus(1L))
			.where(ACCESS_ROLE.CODE.eq(code).and(ACCESS_ROLE.VERSION.eq(version)))
			.execute());
	}

	/**
	 * 验证乐观写入成功。
	 * @param rows 影响行数
	 */
	private void changed(int rows) {
		if (rows != 1)
			throw new BusinessException(409, "VERSION_CONFLICT", "角色已被修改，请刷新");
	}

	/**
	 * 删除无成员角色。
	 * @param code 编码
	 * @param version 预期版本
	 */
	@Override
	public void delete(String code, long version) {
		if (db().fetchExists(ACCESS_SUBJECT_ROLE, ACCESS_SUBJECT_ROLE.ROLE_CODE.eq(code)))
			throw new BusinessException(409, "ROLE_HAS_MEMBERS", "请先撤销角色成员");
		db().deleteFrom(ACCESS_ROLE_PERMISSION).where(ACCESS_ROLE_PERMISSION.ROLE_CODE.eq(code)).execute();
		changed(db().deleteFrom(ACCESS_ROLE)
			.where(ACCESS_ROLE.CODE.eq(code).and(ACCESS_ROLE.VERSION.eq(version)))
			.execute());
	}

	/**
	 * 查询权限关联。
	 * @param code 角色编码
	 * @return 权限编码
	 */
	@Override
	public List<String> rolePermissions(String code) {
		return db().select(ACCESS_ROLE_PERMISSION.PERMISSION_CODE)
			.from(ACCESS_ROLE_PERMISSION)
			.where(ACCESS_ROLE_PERMISSION.ROLE_CODE.eq(code))
			.orderBy(ACCESS_ROLE_PERMISSION.PERMISSION_CODE)
			.fetch(ACCESS_ROLE_PERMISSION.PERMISSION_CODE);
	}

	/**
	 * 替换权限关联。
	 * @param code 角色编码
	 * @param permissions 权限集合
	 */
	@Override
	public void savePermissions(String code, Set<String> permissions) {
		db().deleteFrom(ACCESS_ROLE_PERMISSION).where(ACCESS_ROLE_PERMISSION.ROLE_CODE.eq(code)).execute();
		for (String permission : permissions)
			db().insertInto(ACCESS_ROLE_PERMISSION)
				.set(ACCESS_ROLE_PERMISSION.ROLE_CODE, code)
				.set(ACCESS_ROLE_PERMISSION.PERMISSION_CODE, permission)
				.execute();
	}

	/**
	 * 转换目录投影。
	 * @param row 数据记录
	 * @return 最小身份信息
	 */
	private IdentityView identity(Record row) {
		return new IdentityView(row.get(ACCESS_IDENTITY.ISSUER), row.get(ACCESS_IDENTITY.SUBJECT),
				row.get(ACCESS_IDENTITY.USERNAME));
	}

	/**
	 * 分页查询身份目录。
	 * @param q 搜索词
	 * @param page 页码
	 * @param size 页大小
	 * @return 目录分页
	 */
	@Override
	public AccessPage<IdentityView> identities(String q, int page, int size) {
		Condition condition = ACCESS_IDENTITY.USERNAME.containsIgnoreCase(q)
			.or(ACCESS_IDENTITY.SUBJECT.containsIgnoreCase(q));
		return new AccessPage<>(db().selectFrom(ACCESS_IDENTITY)
			.where(condition)
			.orderBy(ACCESS_IDENTITY.ISSUER, ACCESS_IDENTITY.SUBJECT)
			.limit(size)
			.offset((page - 1) * size)
			.fetch(this::identity), db().fetchCount(ACCESS_IDENTITY, condition));
	}

	/**
	 * 查询有界成员清单。
	 * @param code 角色编码
	 * @return 成员，超过首期限额拒绝
	 */
	@Override
	public List<IdentityView> members(String code) {
		List<IdentityView> members = db()
			.select(ACCESS_SUBJECT_ROLE.ISSUER, ACCESS_SUBJECT_ROLE.SUBJECT, ACCESS_IDENTITY.USERNAME)
			.from(ACCESS_SUBJECT_ROLE)
			.leftJoin(ACCESS_IDENTITY)
			.on(ACCESS_IDENTITY.ISSUER.eq(ACCESS_SUBJECT_ROLE.ISSUER)
				.and(ACCESS_IDENTITY.SUBJECT.eq(ACCESS_SUBJECT_ROLE.SUBJECT)))
			.where(ACCESS_SUBJECT_ROLE.ROLE_CODE.eq(code))
			.orderBy(ACCESS_SUBJECT_ROLE.ISSUER, ACCESS_SUBJECT_ROLE.SUBJECT)
			.limit(1001)
			.fetch(r -> new IdentityView(r.get(ACCESS_SUBJECT_ROLE.ISSUER), r.get(ACCESS_SUBJECT_ROLE.SUBJECT),
					r.get(ACCESS_IDENTITY.USERNAME) == null ? "" : r.get(ACCESS_IDENTITY.USERNAME)));
		if (members.size() > 1000)
			throw new BusinessException(409, "MEMBER_LIMIT", "角色成员超过首期管理上限");
		return members;
	}

	/**
	 * 校验目录身份存在。
	 * @param issuer 签发者
	 * @param subject 主体
	 * @return 是否存在
	 */
	@Override
	public boolean known(String issuer, String subject) {
		return db().fetchExists(ACCESS_IDENTITY,
				ACCESS_IDENTITY.ISSUER.eq(issuer).and(ACCESS_IDENTITY.SUBJECT.eq(subject)));
	}

	/**
	 * 修改成员关系。
	 * @param code 角色编码
	 * @param issuer 签发者
	 * @param subject 主体
	 * @param assign 是否新增
	 */
	@Override
	public void member(String code, String issuer, String subject, boolean assign) {
		if (assign)
			db().insertInto(ACCESS_SUBJECT_ROLE)
				.set(ACCESS_SUBJECT_ROLE.ISSUER, issuer)
				.set(ACCESS_SUBJECT_ROLE.SUBJECT, subject)
				.set(ACCESS_SUBJECT_ROLE.ROLE_CODE, code)
				.set(ACCESS_SUBJECT_ROLE.GRANTED_AT, OffsetDateTime.now())
				.onConflictDoNothing()
				.execute();
		else
			db().deleteFrom(ACCESS_SUBJECT_ROLE)
				.where(ACCESS_SUBJECT_ROLE.ROLE_CODE.eq(code)
					.and(ACCESS_SUBJECT_ROLE.ISSUER.eq(issuer))
					.and(ACCESS_SUBJECT_ROLE.SUBJECT.eq(subject)))
				.execute();
	}

	/**
	 * 更新最小身份信息。
	 * @param identity 验证后的身份
	 */
	@Override
	public void observe(AuthenticatedIdentity identity) {
		String username = identity.username() == null ? "" : identity.username();
		db().insertInto(ACCESS_IDENTITY)
			.set(ACCESS_IDENTITY.ISSUER, identity.issuer())
			.set(ACCESS_IDENTITY.SUBJECT, identity.subject())
			.set(ACCESS_IDENTITY.USERNAME, username)
			.onConflict(ACCESS_IDENTITY.ISSUER, ACCESS_IDENTITY.SUBJECT)
			.doUpdate()
			.set(ACCESS_IDENTITY.USERNAME, username)
			.execute();
	}

	/**
	 * 保存目标与权限快照。
	 * @param actor 操作者
	 * @param operation 操作
	 * @param role 角色快照
	 * @param issuer 目标签发者
	 * @param subject 目标主体
	 */
	@Override
	public void audit(AuthenticatedIdentity actor, String operation, RoleView role, String issuer, String subject) {
		db().insertInto(ACCESS_MANAGEMENT_AUDIT)
			.set(ACCESS_MANAGEMENT_AUDIT.ID, UUID.randomUUID())
			.set(ACCESS_MANAGEMENT_AUDIT.ACTOR_ISSUER, actor.issuer())
			.set(ACCESS_MANAGEMENT_AUDIT.ACTOR_SUBJECT, actor.subject())
			.set(ACCESS_MANAGEMENT_AUDIT.OPERATION, operation)
			.set(ACCESS_MANAGEMENT_AUDIT.ROLE_CODE, role.code())
			.set(ACCESS_MANAGEMENT_AUDIT.TARGET_ISSUER, issuer)
			.set(ACCESS_MANAGEMENT_AUDIT.TARGET_SUBJECT, subject)
			.set(ACCESS_MANAGEMENT_AUDIT.VERSION, role.version())
			.set(ACCESS_MANAGEMENT_AUDIT.PERMISSION_CODES, String.join(",", rolePermissions(role.code())))
			.execute();
	}

	/**
	 * 启动同步可信模块声明，保留停用状态。
	 * @param definitions 权限定义
	 */
	@Override
	public void synchronize(List<PermissionDefinition> definitions) {
		for (PermissionDefinition definition : definitions) {
			db().insertInto(ACCESS_PERMISSION)
				.set(ACCESS_PERMISSION.CODE, definition.code())
				.set(ACCESS_PERMISSION.NAME, definition.name())
				.onConflict(ACCESS_PERMISSION.CODE)
				.doUpdate()
				.set(ACCESS_PERMISSION.NAME, definition.name())
				.execute();
			db().insertInto(ACCESS_ROLE_PERMISSION)
				.set(ACCESS_ROLE_PERMISSION.ROLE_CODE, "system_admin")
				.set(ACCESS_ROLE_PERMISSION.PERMISSION_CODE, definition.code())
				.onConflictDoNothing()
				.execute();
		}
	}

	@Override
	public List<String> enabledPermissions(List<String> codes) {
		return db().select(ACCESS_PERMISSION.CODE)
			.from(ACCESS_PERMISSION)
			.where(ACCESS_PERMISSION.ENABLED.isTrue().and(ACCESS_PERMISSION.CODE.in(codes)))
			.fetch(ACCESS_PERMISSION.CODE);
	}

}
