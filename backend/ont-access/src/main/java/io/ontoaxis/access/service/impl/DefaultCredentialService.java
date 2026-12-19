package io.ontoaxis.access.service.impl;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import java.util.TreeSet;

import io.ontoaxis.access.dto.MachineMcpDTO;
import io.ontoaxis.access.dto.MachineMcpCallDTO;
import io.ontoaxis.access.entity.OntMcpCall;
import io.ontoaxis.access.repository.McpCallRepository;
import io.ontoaxis.access.security.McpToolPermissions;
import org.springframework.beans.factory.ObjectProvider;
import io.ontoaxis.access.dto.CredentialDTO;
import io.ontoaxis.access.dto.CredentialIdentityDTO;
import io.ontoaxis.access.dto.IssuedTokenDTO;
import io.ontoaxis.access.dto.MachineApplicationDTO;
import io.ontoaxis.access.entity.OntAccessCredential;
import io.ontoaxis.access.repository.AccessCredentialRepository;
import io.ontoaxis.access.security.CredentialScopes;
import io.ontoaxis.access.security.PersonalToken;
import io.ontoaxis.access.service.CredentialService;
import io.ontoaxis.core.util.SafeLogger;
import io.ontoaxis.core.audit.RecordAuditUtils;
import io.ontoaxis.core.dto.ChangeAuditLogDTO;
import io.ontoaxis.core.dto.EffectiveAuthorizationDTO;
import io.ontoaxis.core.dto.RecordAuditDTO;
import io.ontoaxis.core.dto.UserDataScopeDTO;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.pagination.AccessPage;
import io.ontoaxis.core.security.authorization.MachineRoleProvider;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 个人令牌与接入应用的凭据生命周期的业务实现。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Service
public class DefaultCredentialService implements CredentialService {

	private static final SafeLogger LOG = SafeLogger.getLogger(DefaultCredentialService.class);

	private final Optional<McpCallRepository> calls;

	// 工具可能依赖凭据服务，只有在签发或编辑授权时才需要解析运行时目录。
	private final ObjectProvider<McpToolPermissions> tools;

	private final Optional<AccessCredentialRepository> accessCredentialRepository;

	private final ApplicationEventPublisher applicationEventPublisher;

	private final MachineRoleProvider machineRoleProvider;

	/**
	 * 注入个人令牌与接入应用的凭据生命周期的依赖。
	 * @param calls 工具调用记录
	 * @param tools 由 MCP 模块提供的工具目录
	 * @param accessCredentialRepository 无数据库时不可管理凭据
	 * @param applicationEventPublisher 提交后审计事件
	 * @param machineRoleProvider 业务角色授权来源
	 */
	public DefaultCredentialService(Optional<AccessCredentialRepository> accessCredentialRepository,
			ApplicationEventPublisher applicationEventPublisher, MachineRoleProvider machineRoleProvider,
			Optional<McpCallRepository> calls, ObjectProvider<McpToolPermissions> tools) {
		this.tools = tools;
		this.calls = calls;
		this.accessCredentialRepository = accessCredentialRepository;
		this.applicationEventPublisher = applicationEventPublisher;
		this.machineRoleProvider = machineRoleProvider;
	}

	@Override
	@Transactional(readOnly = true)
	public MachineMcpDTO machineMcp(UserDataScopeDTO scope, String id) {
		var credential = machine(scope, id);
		var available = this.tools.getObject().available(decodeScopes(credential));
		var recent = calls.orElseThrow()
			.findTop20ByCredentialIdOrderByCreateTimeDescIdDesc(id)
			.stream()
			.map(row -> new MachineMcpCallDTO(row.getTool(), row.getStatus(), row.getDurationMs(),
					row.getCreateTime().toString()))
			.toList();
		return new MachineMcpDTO(credential.getVersion(), decode(credential.getMcpTools()),
				decode(credential.getMcpResources()), available, recent);
	}

	@Override
	@Transactional
	public void saveMachineMcp(AuthenticatedIdentity actor, UserDataScopeDTO scope, String id, long version,
			Set<String> tools, Set<String> resources) {
		var credential = lockCredential(actor, id, version, true);
		machine(scope, id);
		var catalog = this.tools.getObject();
		if (!catalog.available(decodeScopes(credential)).containsAll(tools) || resources.size() > 100
				|| resources.stream().anyMatch(item -> !catalog.validResource(item)))
			throw new BusinessException(422, "INVALID_MCP_GRANT", "请核对工具范围、资源标识和发布版本");
		credential.setMcpTools(String.join(",", new TreeSet<>(tools)));
		credential.setMcpResources(String.join(",", new TreeSet<>(resources)));
		saveCredential(credential, actor, "MACHINE_MCP_UPDATED");
		LOG.info("更新机器应用 MCP 授权 applicationId={} tools={} resources={} version={}", id, tools.size(), resources.size(),
				credential.getVersion());
	}

	private OntAccessCredential machine(UserDataScopeDTO scope, String id) {
		return requireRepository().machine(scope, id)
			.orElseThrow(() -> new BusinessException(404, "CREDENTIAL_NOT_FOUND", "接入应用不存在"));
	}

	@Override
	@Transactional
	public void recordMcpCall(CredentialIdentityDTO identity, AuthenticatedIdentity actor, String tool, String status,
			long durationMs) {
		if (!identity.issuer().equals(actor.issuer()) || !identity.subject().equals(actor.subject()))
			throw invalidCredential();
		var entry = new OntMcpCall(identity.id(), tool, status, durationMs);
		entry.setId(java.util.UUID.randomUUID().toString());
		RecordAuditUtils.created(entry, actor);
		calls.orElseThrow().save(entry);
	}

	@Override
	@Transactional(readOnly = true)
	public AccessPage<CredentialDTO> findPersonalTokens(AuthenticatedIdentity actor, int page, int size) {
		io.ontoaxis.core.pagination.PageRequest.validateSearch("", page, size);
		Page<OntAccessCredential> result = requireRepository()
			.findByIssuerAndOwnerSubjectAndClientIdIsNullOrderByValidAfterDescIdDesc(actor.issuer(), actor.subject(),
					PageRequest.of(page - 1, size));
		return new AccessPage<>(result.getContent().stream().map(this::toCredentialDTO).toList(),
				result.getTotalElements());
	}

	@Override
	@Transactional(readOnly = true)
	public List<String> availableClients(String issuer, List<String> ids) {
		if (ids.isEmpty())
			return List.of();
		Set<String> registered = requireRepository().registeredClientIds(issuer, ids);
		return ids.stream().filter(id -> !registered.contains(id)).toList();
	}

	@Override
	@Transactional(readOnly = true)
	public AccessPage<CredentialDTO> findMachineApplications(UserDataScopeDTO scope, int page, int size) {
		io.ontoaxis.core.pagination.PageRequest.validateSearch("", page, size);
		Page<OntAccessCredential> result = requireRepository().findMachineApplications(scope,
				PageRequest.of(page - 1, size));
		return new AccessPage<>(result.getContent().stream().map(this::toCredentialDTO).toList(),
				result.getTotalElements());
	}

	@Override
	@Transactional
	public IssuedTokenDTO createToken(AuthenticatedIdentity actor, Set<String> permissions, String name,
			Set<String> scopes, Integer days) {
		return issueToken(actor, permissions, name, scopes, days == null ? 7 : days, "TOKEN_CREATED");
	}

	@Override
	@Transactional
	public IssuedTokenDTO rotateToken(AuthenticatedIdentity actor, Set<String> permissions, String id, long version) {
		OntAccessCredential old = lockCredential(actor, id, version, false);
		if (old.getRevokedAt() != null || !old.getExpiresAt().isAfter(now()))
			throw credentialConflict();
		int days = Math.toIntExact(java.time.temporal.ChronoUnit.DAYS.between(old.getValidAfter(), old.getExpiresAt()));
		old.setRevokedAt(now());
		saveCredential(old, actor, "TOKEN_REPLACED");
		return issueToken(actor, permissions, old.getName(), decodeScopes(old), days, "TOKEN_ROTATED");
	}

	@Override
	@Transactional
	public void revokeToken(AuthenticatedIdentity actor, String id, long version) {
		OntAccessCredential value = lockCredential(actor, id, version, false);
		if (value.getRevokedAt() != null)
			throw credentialConflict();
		value.setRevokedAt(now());
		saveCredential(value, actor, "TOKEN_REVOKED");
	}

	@Override
	@Transactional
	public void saveMachine(AuthenticatedIdentity actor, Set<String> permissions, String id,
			MachineApplicationDTO command) {
		boolean creating = id == null;
		if (creating != (command.version() == null))
			throw credentialConflict();
		OntAccessCredential value = creating ? new OntAccessCredential()
				: lockCredential(actor, id, command.version(), true);
		if (!creating
				&& (!value.getClientId().equals(command.clientId()) || !value.getSubject().equals(command.subject())))
			throw new BusinessException(409, "CLIENT_MISMATCH", "客户端或服务账号已变化，请停用旧应用并重新登记");
		AuthenticatedIdentity machine = new AuthenticatedIdentity(actor.issuer(), command.subject(),
				command.clientId());
		EffectiveAuthorizationDTO current = this.machineRoleProvider.loadMachineAuthorization(machine,
				command.roleId());
		CredentialScopes.encode(command.scopes(), permissions);
		value.setScopes(CredentialScopes.encodeMachine(command.scopes(), current.permissions()));
		// 收回委派范围时同步撤销工具，避免再次扩大范围时旧工具自动恢复。
		if (!creating) {
			var tools = new TreeSet<>(decode(value.getMcpTools()));
			tools.retainAll(this.tools.getObject().available(command.scopes()));
			value.setMcpTools(String.join(",", tools));
		}
		if (creating)
			value.setId(UUID.randomUUID().toString());
		value.setName(command.name().strip());
		value.setIssuer(actor.issuer());
		value.setSubject(command.subject());
		value.setClientId(command.clientId());
		value.setOwnerName(command.ownerName());
		value.setOwnerSubject(command.ownerSubject());
		value.setRoleId(command.roleId());
		value.setPurpose(command.purpose().strip());
		value.setValidAfter(now());
		try {
			saveCredential(value, actor, creating ? "MACHINE_REGISTERED" : "MACHINE_UPDATED");
		}
		catch (DataIntegrityViolationException exception) {
			throw new BusinessException(409, "CLIENT_EXISTS", "此客户端或服务账号已登记，请检查应用列表");
		}
	}

	@Override
	@Transactional
	public void changeMachineState(AuthenticatedIdentity actor, String id, long version, boolean enabled,
			String subject) {
		OntAccessCredential value = lockCredential(actor, id, version, true);
		if (enabled == (value.getRevokedAt() == null))
			throw credentialConflict();
		if (enabled) {
			if (!value.getSubject().equals(subject))
				throw credentialConflict();
			EffectiveAuthorizationDTO current = this.machineRoleProvider.loadMachineAuthorization(
					new AuthenticatedIdentity(actor.issuer(), subject, value.getClientId()), value.getRoleId());
			CredentialScopes.encodeMachine(decodeScopes(value), current.permissions());
			value.setValidAfter(now());
		}
		value.setRevokedAt(enabled ? null : now());
		saveCredential(value, actor, enabled ? "MACHINE_ENABLED" : "MACHINE_DISABLED");
	}

	@Override
	@Transactional
	public void invalidateMachineTokens(AuthenticatedIdentity actor, String id, long version) {
		OntAccessCredential value = lockCredential(actor, id, version, true);
		if (value.getRevokedAt() != null)
			throw credentialConflict();
		value.setValidAfter(now());
		saveCredential(value, actor, "MACHINE_INVALIDATED");
	}

	@Override
	@Transactional(readOnly = true)
	public CredentialIdentityDTO findToken(String digest) {
		return requireActiveCredential(
				requireRepository().findByDigest(digest).orElseThrow(DefaultCredentialService::invalidCredential));
	}

	@Override
	@Transactional(readOnly = true)
	public CredentialIdentityDTO findMachine(String issuer, String clientId) {
		return requireActiveCredential(requireRepository().findByIssuerAndClientId(issuer, clientId)
			.orElseThrow(DefaultCredentialService::invalidCredential));
	}

	@Override
	@Transactional
	public void requirePersonal(AuthenticatedIdentity actor, String id, long version, Set<String> required) {
		var value = lockCredential(actor, id, version, false);
		var now = now();
		if (!actor.subject().equals(value.getSubject()) || value.getRevokedAt() != null
				|| value.getValidAfter().isAfter(now) || value.getExpiresAt() == null
				|| !value.getExpiresAt().isAfter(now) || !decodeScopes(value).containsAll(required))
			throw new BusinessException(409, "MCP_TOKEN_INVALID", "发起请求的个人令牌已失效或未获授权");
	}

	@Override
	@Transactional
	public void recordUse(CredentialIdentityDTO credential, AuthenticatedIdentity actor) {
		if (requireRepository().markUsed(credential.id(), credential.version(), now()) != 1)
			throw invalidCredential();
		publishCredentialAudit(credential.clientId() == null ? "PERSONAL_TOKEN" : "MACHINE_APPLICATION",
				credential.id(), credential.version(), actor, "CREDENTIAL_USED", Map.of("scopes", credential.scopes()));
	}

	/**
	 * 签发个人令牌并保存摘要和授权上限。
	 * @param actor 当前持有人
	 * @param permissions 当前可授权的功能
	 * @param name 令牌名称
	 * @param requested 请求范围
	 * @param days 有效天数
	 * @param operation 创建或轮换的审计编码
	 * @return 仅交付一次的令牌
	 */
	private IssuedTokenDTO issueToken(AuthenticatedIdentity actor, Set<String> permissions, String name,
			Set<String> requested, int days, String operation) {
		if (days < 1 || days > 30)
			throw new BusinessException(400, "INVALID_TOKEN_DURATION", "个人令牌有效期须为 1 至 30 天");
		OntAccessCredential value = new OntAccessCredential();
		value.setId(UUID.randomUUID().toString());
		value.setName(name.strip());
		value.setIssuer(actor.issuer());
		value.setSubject(actor.subject());
		value.setOwnerSubject(actor.subject());
		String owner = actor.displayName() == null || actor.displayName().isBlank() ? actor.username()
				: actor.displayName();
		value.setOwnerName(owner == null || owner.isBlank() ? "本人" : owner);
		value.setScopes(CredentialScopes.encode(requested, permissions));
		if (requested.contains("mcp:action:execute") && !tools.getObject().supports("mcp:action:execute", requested))
			throw new BusinessException(422, "INCOMPLETE_MCP_SCOPE", "发起动作还需委派对象、关联读取和动作预检权限");
		value.setValidAfter(now());
		value.setExpiresAt(value.getValidAfter().plusDays(days));
		String token = PersonalToken.generate();
		value.setDigest(PersonalToken.digest(token));
		saveCredential(value, actor, operation);
		return new IssuedTokenDTO(token);
	}

	/**
	 * 按身份源、持有人和凭据类型划分操作边界，锁定后检查版本。
	 * @param actor 当前操作人
	 * @param id 目标凭据标识
	 * @param version 预期版本
	 * @param machine 是否管理接入应用
	 * @return 已锁定的匹配凭据
	 */
	private OntAccessCredential lockCredential(AuthenticatedIdentity actor, String id, long version, boolean machine) {
		OntAccessCredential value = requireRepository().findForUpdate(id)
			.filter(row -> actor.issuer().equals(row.getIssuer()) && machine == (row.getClientId() != null)
					&& (machine || actor.subject().equals(row.getOwnerSubject())))
			.orElseThrow(() -> new BusinessException(404, "CREDENTIAL_NOT_FOUND", "凭据不存在"));
		if (value.getVersion() != version)
			throw credentialConflict();
		return value;
	}

	/**
	 * 新增或更新凭据并发布脱敏的管理变更。
	 * @param value 个人令牌或接入应用
	 * @param actor 当前操作人
	 * @param operation 管理操作编码
	 */
	private void saveCredential(OntAccessCredential value, AuthenticatedIdentity actor, String operation) {
		if (value.getCreateTime() == null) {
			RecordAuditUtils.created(value, actor);
		}
		else {
			RecordAuditUtils.updated(value, actor);
		}
		OntAccessCredential saved = requireRepository().saveAndFlush(value);
		publishCredentialAudit(saved.getClientId() == null ? "PERSONAL_TOKEN" : "MACHINE_APPLICATION", saved.getId(),
				saved.getVersion(), actor, operation, Map.of("name", saved.getName(), "scopes", decodeScopes(saved),
						"enabled", saved.getRevokedAt() == null));
	}

	/**
	 * 发布凭据操作事件，由已有的审计监听器在提交后独立记录。
	 * @param resource 凭据类型
	 * @param id 凭据标识
	 * @param version 管理版本
	 * @param actor 实际调用身份
	 * @param operation 操作编码
	 * @param state 仅含业务字段的结果快照，排除实体、摘要和原文
	 */
	private void publishCredentialAudit(String resource, String id, long version, AuthenticatedIdentity actor,
			String operation, Map<String, Object> state) {
		this.applicationEventPublisher.publishEvent(new ChangeAuditLogDTO(resource, id, operation, actor,
				"PERSONAL_TOKEN".equals(resource) ? "个人访问令牌" : "接入应用", null, state, null, version));
	}

	/**
	 * 提取可展示的管理信息。
	 * @param value 凭据实体
	 * @return 不含摘要和令牌的元数据
	 */
	private CredentialDTO toCredentialDTO(OntAccessCredential value) {
		return new CredentialDTO(value.getId(), value.getOwnerSubject(), value.getOwnerName(), value.getName(),
				decodeScopes(value), value.getClientId(), value.getRoleId(), value.getPurpose(), value.getValidAfter(),
				value.getExpiresAt(), value.getRevokedAt(), value.getLastUsedAt(), value.getVersion(),
				RecordAuditDTO.from(value));
	}

	/**
	 * 校验撤销状态及有效期。
	 * @param value 已匹配的凭据
	 * @return 外部请求的身份绑定及授权上限
	 */
	private CredentialIdentityDTO requireActiveCredential(OntAccessCredential value) {
		OffsetDateTime time = now();
		if (value.getRevokedAt() != null || value.getValidAfter().isAfter(time)
				|| (value.getExpiresAt() != null && !value.getExpiresAt().isAfter(time)))
			throw invalidCredential();
		return new CredentialIdentityDTO(value.getId(), value.getIssuer(), value.getSubject(), value.getRoleId(),
				value.getClientId(), decodeScopes(value), value.getValidAfter(), value.getExpiresAt(),
				value.getVersion(), decode(value.getMcpTools()), decode(value.getMcpResources()));
	}

	private static Set<String> decode(String stored) {
		return stored.isEmpty() ? Set.of() : Set.of(stored.split(","));
	}

	/**
	 * 解析已校验的权限编码。
	 * @param value 凭据实体
	 * @return 授权上限集合
	 */
	private static Set<String> decodeScopes(OntAccessCredential value) {
		return Set.of(value.getScopes().split(","));
	}

	/**
	 * 按 PostgreSQL 微秒精度取时。
	 * @return 当前 UTC 时间
	 */
	private static OffsetDateTime now() {
		return OffsetDateTime.now(ZoneOffset.UTC).truncatedTo(java.time.temporal.ChronoUnit.MICROS);
	}

	/**
	 * 未装配数据库时拒绝凭据操作。
	 * @return 凭据仓储
	 */
	private AccessCredentialRepository requireRepository() {
		return this.accessCredentialRepository
			.orElseThrow(() -> new BusinessException(503, "CREDENTIAL_STORE_UNAVAILABLE", "凭据服务暂不可用"));
	}

	/**
	 * 屏蔽无效凭据的具体状态。
	 * @return 统一的凭据错误
	 */
	private static BusinessException invalidCredential() {
		return new BusinessException(401, "INVALID_CREDENTIAL", "访问凭据无效");
	}

	/**
	 * 避免过期操作覆盖当前状态。
	 * @return 需要刷新后重试的冲突错误
	 */
	private static BusinessException credentialConflict() {
		return new BusinessException(409, "CREDENTIAL_CONFLICT", "凭据状态已变化，请刷新后重试");
	}

}
