package io.ontoaxis.access.service;

import java.util.List;
import java.util.Set;
import java.util.HashSet;
import java.util.Optional;
import io.ontoaxis.access.repository.AccessManagementRepository;
import io.ontoaxis.platform.capability.CapabilityRegistry;
import io.ontoaxis.platform.capability.PermissionDefinition;
import io.ontoaxis.platform.security.identity.AuthenticatedIdentity;
import io.ontoaxis.platform.security.identity.IdentityObservationService;
import io.ontoaxis.platform.web.BusinessException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.oauth2.client.registration.ClientRegistration;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.transaction.support.TransactionSynchronization;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * 在可信会话和实时授权约束下执行角色、权限及成员管理。
 *
 * <p>
 * 通过 {@link AuthorizationService} 向其他模块公开授权门禁， {@link AccessManagementRepository}
 * 负责本模块持久化与成功审计， {@link CapabilityRegistry} 限定代码已声明的可授权功能。 所有管理写入先取得固定事务锁再重检有效权限及目标版本；
 * 与撤权使用相同锁顺序，审计失败回滚整个用例。提交后记录安全的结果日志。
 * </p>
 *
 * @author 乌草坡
 * @since 0.1.0-SNAPSHOT
 */
public class AccessManagementService implements AuthorizationService, IdentityObservationService {

	public static final String MANAGE = "system:authorization:manage";

	private static final Logger logger = LoggerFactory.getLogger(AccessManagementService.class);

	private final AccessManagementRepository accessManagementRepository;

	private final Optional<CapabilityRegistry> capabilityRegistry;

	private final Optional<ClientRegistrationRepository> clientRegistrationRepository;

	/**
	 * 创建访问管理用例，明确可信目录和身份源。
	 * @param accessManagementRepository 访问管理持久化能力
	 * @param capabilityRegistry 由可信模块声明汇总的目录
	 * @param clientRegistrationRepository 用于核验签发者的客户端配置
	 */
	public AccessManagementService(AccessManagementRepository accessManagementRepository,
			Optional<CapabilityRegistry> capabilityRegistry,
			Optional<ClientRegistrationRepository> clientRegistrationRepository) {
		this.accessManagementRepository = accessManagementRepository;
		this.capabilityRegistry = capabilityRegistry;
		this.clientRegistrationRepository = clientRegistrationRepository;
	}

	/**
	 * 取得可信当前身份。
	 * @return 用例执行结果
	 */
	private AuthenticatedIdentity actor() {
		Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
		if (authentication == null || !authentication.isAuthenticated()
				|| !(authentication.getPrincipal() instanceof OidcUser user))
			throw new BusinessException(401, "AUTHENTICATION_REQUIRED", "请先登录");
		if (user.getIssuer() == null || !trusted(user.getIssuer().toString()))
			throw new BusinessException(401, "UNTRUSTED_IDENTITY", "身份源不可信");
		return new AuthenticatedIdentity(user.getIssuer().toString(), user.getSubject(), user.getPreferredUsername());
	}

	/**
	 * 查询当前会话实时有效权限。
	 * @return 用例执行结果
	 */
	@Override
	public Set<String> currentPermissions() {
		Set<String> result = new HashSet<>(this.accessManagementRepository.permissions(actor()));
		result.retainAll(definitions().stream().map(PermissionDefinition::code).toList());
		return Set.copyOf(result);
	}

	/**
	 * 检查当前身份是否持有指定权限。
	 * @param code 稳定角色或权限编码
	 */
	@Override
	public void requirePermission(String code) {
		if (!currentPermissions().contains(code))
			throw new BusinessException(403, "PERMISSION_DENIED", "没有操作权限");
	}

	/**
	 * 在已有事务中锁定授权变更并实时复验。
	 * @param code 稳定角色或权限编码
	 */
	@Override
	public void requirePermissionForWrite(String code) {
		if (!TransactionSynchronizationManager.isActualTransactionActive())
			throw new IllegalStateException("写入鉴权需要已有事务");
		this.accessManagementRepository.lock();
		requirePermission(code);
	}

	/**
	 * 读取代码注册的可信权限声明。
	 * @return 用例执行结果
	 */
	private List<PermissionDefinition> definitions() {
		return this.capabilityRegistry.map(CapabilityRegistry::permissions).orElse(List.of());
	}

	/**
	 * 执行权限目录查询用例。
	 * @return 用例执行结果
	 */
	public List<PermissionDefinition> permissions() {
		requirePermission(MANAGE);
		return definitions();
	}

	/**
	 * 执行角色分页查询用例。
	 * @param q 按编码或名称匹配的搜索词
	 * @param page 从一开始的页码
	 * @param pageSize 每页数量，一至一百
	 * @return 用例执行结果
	 */
	public AccessPage<RoleView> roles(String q, int page, int pageSize) {
		requirePermission(MANAGE);
		pagination(q, page, pageSize);
		return this.accessManagementRepository.roles(q, page, pageSize);
	}

	/**
	 * 限制搜索长度、分页大小及偏移范围。
	 * @param q 按编码或名称匹配的搜索词
	 * @param page 从一开始的页码
	 * @param size 每页数量，一至一百
	 */
	private void pagination(String q, int page, int size) {
		if (q == null || q.length() > 128 || page < 1 || page > 100000 || size < 1 || size > 100)
			bad("分页或搜索条件不合法");
	}

	/**
	 * 验证角色展示名称的长度及非空约束。
	 * @param name 角色显示名称，不超过一百二十八字
	 */
	private void name(String name) {
		if (name == null || name.isBlank() || name.length() > 128)
			bad("请输入不超过128字的名称");
	}

	/**
	 * 以统一输入错误拒绝非法命令。
	 * @param message 面向用户的输入错误说明
	 */
	private void bad(String message) {
		throw new BusinessException(400, "INVALID_INPUT", message);
	}

	/**
	 * 校验角色当前版本以及内置角色保护。
	 * @param code 稳定角色或权限编码
	 * @param version 客户端读取的预期角色版本
	 * @param protect 是否拒绝修改内置角色
	 * @return 用例执行结果
	 */
	private RoleView version(String code, long version, boolean protect) {
		RoleView role = this.accessManagementRepository.role(code);
		if (role.version() != version)
			throw new BusinessException(409, "VERSION_CONFLICT", "角色已被修改，请刷新");
		if (protect && role.builtin())
			throw new BusinessException(403, "BUILTIN_ROLE", "内置角色不能修改");
		return role;
	}

	/**
	 * 记录角色操作与权限快照并返回最新版本。
	 * @param operation 稳定管理操作类型
	 * @param code 稳定角色或权限编码
	 * @param issuer 目标身份的可信签发者
	 * @param subject 目标身份在签发者内的稳定标识
	 * @return 用例执行结果
	 */
	private RoleView audit(String operation, String code, String issuer, String subject) {
		RoleView result = this.accessManagementRepository.role(code);
		this.accessManagementRepository.audit(actor(), operation, result, issuer, subject);
		logAfterCommit(operation, result);
		return result;
	}

	/**
	 * 执行角色创建用例。
	 * @param code 稳定角色或权限编码
	 * @param name 角色显示名称，不超过一百二十八字
	 * @param enabled 角色启用状态
	 * @return 用例执行结果
	 */
	@Transactional
	public RoleView create(String code, String name, boolean enabled) {
		requirePermissionForWrite(MANAGE);
		name(name);
		if (code == null || !code.matches("[a-z][a-z0-9_-]{0,63}"))
			bad("角色编码不合法");
		this.accessManagementRepository.create(code, name, enabled);
		return audit("ROLE_CREATED", code, null, null);
	}

	/**
	 * 执行角色更新用例。
	 * @param code 稳定角色或权限编码
	 * @param name 角色显示名称，不超过一百二十八字
	 * @param enabled 角色启用状态
	 * @param version 客户端读取的预期角色版本
	 * @return 用例执行结果
	 */
	@Transactional
	public RoleView update(String code, String name, boolean enabled, long version) {
		requirePermissionForWrite(MANAGE);
		version(code, version, true);
		name(name);
		// 启用角色同样会委派其已有权限，须复核当前管理者范围。
		delegateExisting(this.accessManagementRepository.rolePermissions(code));
		this.accessManagementRepository.update(code, name, enabled, version);
		return audit("ROLE_UPDATED", code, null, null);
	}

	/**
	 * 执行角色删除用例。
	 * @param code 稳定角色或权限编码
	 * @param version 客户端读取的预期角色版本
	 */
	@Transactional
	public void delete(String code, long version) {
		requirePermissionForWrite(MANAGE);
		RoleView role = version(code, version, true);
		delegateExisting(this.accessManagementRepository.rolePermissions(code));
		this.accessManagementRepository.audit(actor(), "ROLE_DELETED", role, null, null);
		this.accessManagementRepository.delete(code, version);
		logAfterCommit("ROLE_DELETED", role);
	}

	/**
	 * 查询目标角色已配置的权限。
	 * @param code 稳定角色或权限编码
	 * @return 用例执行结果
	 */
	public List<String> rolePermissions(String code) {
		requirePermission(MANAGE);
		this.accessManagementRepository.role(code);
		return this.accessManagementRepository.rolePermissions(code);
	}

	/**
	 * 禁止委派或移除超出操作者持有范围的权限。
	 * @param permissions 需要委派的权限编码集合
	 */
	private void delegate(List<String> permissions) {
		if (!currentPermissions().containsAll(permissions))
			throw new BusinessException(403, "DELEGATION_DENIED", "不能委派自身未持有的权限");
	}

	/**
	 * 执行角色权限替换用例。
	 * @param code 稳定角色或权限编码
	 * @param permissionCodes 需要完整替换的权限编码集合
	 * @param version 客户端读取的预期角色版本
	 * @return 用例执行结果
	 */
	@Transactional
	public RoleView savePermissions(String code, List<String> permissionCodes, long version) {
		requirePermissionForWrite(MANAGE);
		version(code, version, true);
		if (permissionCodes == null || permissionCodes.size() > 500
				|| permissionCodes.stream().anyMatch(p -> p == null || p.length() > 128))
			bad("权限列表不合法");
		Set<String> declared = new HashSet<>(definitions().stream().map(PermissionDefinition::code).toList());
		if (!declared.containsAll(permissionCodes))
			bad("包含未注册的权限");
		delegate(permissionCodes);
		delegateExisting(this.accessManagementRepository.rolePermissions(code));
		this.accessManagementRepository.savePermissions(code, new HashSet<>(permissionCodes));
		this.accessManagementRepository.bump(code, version);
		return audit("ROLE_PERMISSIONS_UPDATED", code, null, null);
	}

	/**
	 * 执行身份目录查询用例。
	 * @param q 按编码或名称匹配的搜索词
	 * @param page 从一开始的页码
	 * @param size 每页数量，一至一百
	 * @return 用例执行结果
	 */
	public AccessPage<IdentityView> identities(String q, int page, int size) {
		requirePermission(MANAGE);
		pagination(q, page, size);
		return this.accessManagementRepository.identities(q, page, size);
	}

	/**
	 * 执行成员清单查询用例。
	 * @param code 稳定角色或权限编码
	 * @return 用例执行结果
	 */
	public List<IdentityView> members(String code) {
		requirePermission(MANAGE);
		this.accessManagementRepository.role(code);
		return this.accessManagementRepository.members(code);
	}

	/**
	 * 执行成员分配或撤销用例。
	 * @param code 稳定角色或权限编码
	 * @param issuer 目标身份的可信签发者
	 * @param subject 目标身份在签发者内的稳定标识
	 * @param version 客户端读取的预期角色版本
	 * @param assign 是否新增成员，否则撤销
	 * @return 用例执行结果
	 */
	@Transactional
	public RoleView member(String code, String issuer, String subject, long version, boolean assign) {
		requirePermissionForWrite(MANAGE);
		RoleView role = version(code, version, false);
		if (issuer == null || issuer.length() > 512 || subject == null || subject.isBlank() || subject.length() > 255)
			bad("身份不合法");
		boolean admin = this.accessManagementRepository.administrator(actor());
		if (role.builtin() && !admin)
			throw new BusinessException(403, "DELEGATION_DENIED", "不能分配或撤销管理员角色");
		delegateExisting(this.accessManagementRepository.rolePermissions(code));
		if (assign && this.accessManagementRepository.members(code).size() >= 1000)
			throw new BusinessException(409, "MEMBER_LIMIT", "角色成员达到首期上限");
		if (assign && (!role.enabled() || !trusted(issuer) || !this.accessManagementRepository.known(issuer, subject)))
			bad("请选择可信的已登记身份及启用角色");
		if (!assign && code.equals("system_admin")) {
			List<IdentityView> members = this.accessManagementRepository.members(code);
			if (members.size() <= 1
					&& members.stream().anyMatch(i -> i.issuer().equals(issuer) && i.subject().equals(subject)))
				throw new BusinessException(409, "LAST_ADMINISTRATOR", "不能撤销最后一位管理员");
		}
		this.accessManagementRepository.member(code, issuer, subject, assign);
		this.accessManagementRepository.bump(code, version);
		return audit(assign ? "ROLE_MEMBER_ASSIGNED" : "ROLE_MEMBER_REVOKED", code, issuer, subject);
	}

	/**
	 * 校验签发者是否属于配置的可信身份源。
	 * @param issuer 目标身份的可信签发者
	 * @return 用例执行结果
	 */
	private boolean trusted(String issuer) {
		if (this.clientRegistrationRepository.isEmpty())
			return false;
		ClientRegistrationRepository repository = this.clientRegistrationRepository.get();
		ClientRegistration keycloak = repository.findByRegistrationId("keycloak");
		if (keycloak != null && issuer.equals(keycloak.getProviderDetails().getIssuerUri()))
			return true;
		if (repository instanceof Iterable<?> registrations) {
			for (Object value : registrations)
				if (value instanceof ClientRegistration registration
						&& issuer.equals(registration.getProviderDetails().getIssuerUri()))
					return true;
		}
		return false;
	}

	/**
	 * 登记经过框架验证的最小身份映射，不改变角色或应用准入。
	 * @param identity 仅含可信签发者、稳定主体和显示用户名的身份
	 */
	@Override
	@Transactional
	public void observe(AuthenticatedIdentity identity) {
		if (!this.accessManagementRepository.available() || !trusted(identity.issuer()))
			return;
		if (identity.subject() == null || identity.subject().isBlank() || identity.subject().length() > 255
				|| identity.issuer().length() > 512
				|| identity.username() != null && identity.username().length() > 255)
			bad("身份信息超出限制");
		this.accessManagementRepository.observe(identity);
	}

	/**
	 * 启动时同步代码声明的权限，不属于用户管理入口。
	 */
	@Transactional
	public void synchronizeCapabilities() {
		if (this.accessManagementRepository.available()) {
			this.accessManagementRepository.lock();
			this.accessManagementRepository.synchronize(definitions());
		}
	}

	/**
	 * 仅在事务提交后记录管理结果，避免回滚操作被日志误报为成功。
	 * @param operation 受控操作类型
	 * @param role 已提交的角色及版本
	 */
	private void logAfterCommit(String operation, RoleView role) {
		AuthenticatedIdentity identity = actor();
		TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
			@Override
			public void afterCommit() {
				logger.info("角色管理已提交 operation={} roleCode={} version={} actorSubject={}", operation, role.code(),
						role.version(), identity.subject());
			}
		});
	}

	/**
	 * 旧权限中只有仍启用且由模块声明的权限需要委派范围校验。
	 * @param permissions 角色当前关联的权限
	 */
	private void delegateExisting(List<String> permissions) {
		Set<String> declared = new HashSet<>(definitions().stream().map(PermissionDefinition::code).toList());
		delegate(this.accessManagementRepository.enabledPermissions(permissions)
			.stream()
			.filter(declared::contains)
			.toList());
	}

}
