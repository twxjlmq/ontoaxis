package io.ontoaxis.object.service.impl;

import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.IntStream;

import io.ontoaxis.core.dto.EffectiveAuthorizationDTO;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.repository.UuidIdentifier;
import io.ontoaxis.core.security.authorization.AuthorizationDataProvider;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.core.security.identity.IdentityPlatformDirectory;
import io.ontoaxis.core.security.identity.RoleAdmissionLookup;
import io.ontoaxis.core.util.SafeLogger;
import io.ontoaxis.object.dto.ObjectSecurityDTO;
import io.ontoaxis.object.dto.ObjectSecurityPlanDTO;
import io.ontoaxis.object.dto.ObjectSecurityPreviewDTO;
import io.ontoaxis.object.dto.ObjectTypeDefinitionDTO;
import io.ontoaxis.object.security.ObjectApplicationScope;
import io.ontoaxis.object.repository.impl.JooqObjectSecurityRepository;
import io.ontoaxis.object.repository.impl.JooqObjectTypeRepository;

import org.jooq.impl.DSL;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

/**
 * 负责人维护访问策略。实例读取入口在自身快照内取得对应主体的过滤和属性投影计划。 类型修改后旧策略停止授权，直至负责人按新版本重新核验。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Service
public class ObjectSecurityService {

	private static final SafeLogger LOG = SafeLogger.getLogger(ObjectSecurityService.class);

	private static final ObjectSecurityPlanDTO PRIVATE = new ObjectSecurityPlanDTO(false, DSL.trueCondition(),
			List.of(), List.of(), List.of(), Map.of(), Set.of(), Set.of());

	private final JooqObjectTypeRepository types;

	private final JooqObjectSecurityRepository repository;

	private final IdentityPlatformDirectory directory;

	private final AuthorizationDataProvider provider;

	private final RoleAdmissionLookup admission;

	/** 使用所属模块的策略仓储、身份目录与有效授权事实。 */
	public ObjectSecurityService(JooqObjectTypeRepository types, JooqObjectSecurityRepository repository,
			IdentityPlatformDirectory directory, AuthorizationDataProvider provider, RoleAdmissionLookup admission) {
		this.types = types;
		this.repository = repository;
		this.directory = directory;
		this.provider = provider;
		this.admission = admission;
	}

	/** 未配置时返回未启用的空策略。 */
	@Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
	public ObjectSecurityDTO detail(AuthenticatedIdentity actor, String typeId) {
		var type = types.loadTypeSummary(actor, typeId);
		return repository.read(type.id(), type.version());
	}

	/** 保存与对象修改共用类型行锁，同时核验类型和策略版本。 */
	@Transactional
	public ObjectSecurityDTO save(AuthenticatedIdentity actor, String typeId, ObjectSecurityDTO policy) {
		var type = definition(actor, typeId, policy);
		ObjectSecurityRules.validate(policy, type);
		var applications = applications(actor, policy);
		types.lockStatus(actor, typeId);
		checkVersion(types.loadTypeSummary(actor, typeId).version(), policy);
		var saved = repository.save(actor, typeId, policy, applications);
		LOG.info("保存对象访问策略 typeId={} version={} enabled={} rules={}", typeId, saved.version(), saved.enabled(),
				saved.rules().size());
		return saved;
	}

	/** 启用空规则和过期规则仍属受保护状态。 */
	public boolean protectedType(String typeId) {
		return repository.protectedType(typeId);
	}

	/** 按稳定执行主体编译行条件与投影，不对未命中者透露类型存在。 */
	public ObjectSecurityPlanDTO plan(AuthenticatedIdentity actor, String typeId) {
		var scope = ObjectApplicationScope.current();
		if (scope != null && !scope.typeIds().contains(UuidIdentifier.parse(typeId)))
			throw missing();
		var stored = repository.active(actor, typeId);
		if (stored == null && scope != null)
			throw missing();
		if (stored == null)
			return PRIVATE;
		if (!"HIDDEN".equals(stored.definition().visibility())) {
			var plan = rules(actor).compile(stored.policy(), stored.definition(), stored.applications());
			if (!plan.rules().isEmpty())
				return plan;
		}
		LOG.debug("对象访问未获策略授权 typeId={}", typeId);
		throw missing();
	}

	private BusinessException missing() {
		return new BusinessException(404, "OBJECT_TYPE_MISSING", "对象类型或版本不存在");
	}

	/** 目录范围必须在分页和计数之前过滤。 */
	public Set<String> shared(AuthenticatedIdentity actor) {
		return authorized(actor).keySet();
	}

	/** 关联查询逐端应用条件，不可见或因版本变化失效的端点不进入授权集合。 */
	public Map<String, ObjectSecurityPlanDTO> authorized(AuthenticatedIdentity actor) {
		var result = new HashMap<String, ObjectSecurityPlanDTO>();
		var compiler = rules(actor);
		var scope = ObjectApplicationScope.current();
		repository.activeTypes(actor.issuer(), (id, stored) -> {
			if (scope != null && !scope.typeIds().contains(UuidIdentifier.parse(id)))
				return;
			var plan = compiler.compile(stored.policy(), stored.definition(), stored.applications());
			if (!plan.rules().isEmpty())
				result.put(id, plan);
		});
		LOG.trace("计算已授权对象类型 count={}", result.size());
		return Map.copyOf(result);
	}

	/** 仅显示授权结果，样本对象不可用于检查本人无权读取的字段。 */
	@Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
	public ObjectSecurityPreviewDTO preview(EffectiveAuthorizationDTO grant, String typeId, ObjectSecurityDTO policy,
			String kind, String subject, String objectId) {
		var actor = grant.identity();
		var type = definition(actor, typeId, policy);
		ObjectSecurityRules.validate(policy, type);
		if (!policy.enabled())
			return denied("策略未启用，沿用原有负责人范围");
		var target = target(grant, kind, subject);
		if (target == null)
			return denied("目标用户未启用或缺少对象读取权限");
		var clients = applications(actor, policy);
		var plan = "APPLICATION".equals(kind)
				? ObjectApplicationScope.call(subject, Set.of(UuidIdentifier.parse(typeId)),
						() -> rules(target).compile(policy, type, clients))
				: rules(target).compile(policy, type, clients);
		List<Integer> matched;
		if (objectId.isEmpty())
			matched = IntStream.range(0, plan.rules().size()).boxed().toList();
		else {
			if (!grant.permissions().contains("object:instance:read"))
				throw forbidden();
			var existing = plan(actor, typeId);
			if (existing.protectedType() && policy.rules()
				.stream()
				.flatMap(rule -> rule.groups().stream())
				.flatMap(group -> group.conditions().stream())
				.anyMatch(condition -> !existing.searchable().contains(condition.property())))
				throw forbidden();
			var raw = repository.sample(typeId, objectId);
			if (existing.protectedType() && existing.matches(raw).isEmpty())
				throw new BusinessException(404, "OBJECT_SECURITY_SAMPLE", "样本对象不可用");
			matched = plan.matches(raw);
		}
		if (matched.isEmpty())
			return denied("未命中授权规则");
		var plain = new LinkedHashSet<String>();
		var masked = new LinkedHashSet<String>();
		var operations = new LinkedHashSet<String>();
		var editable = new LinkedHashSet<String>();
		for (var index : matched) {
			var row = plan.rules().get(index);
			plain.addAll(row.plain());
			masked.addAll(row.masked());
			operations.addAll(row.operations());
			editable.addAll(row.editable());
		}
		if (objectId.isEmpty()) {
			plain.retainAll(plan.searchable());
		}
		masked.removeAll(plain);
		String reason = objectId.isEmpty() ? "明文列取所有适用规则的交集，操作及可编辑属性仅表示可能范围" : "样本对象命中规则";
		if (!operations.isEmpty())
			reason += "，实际写入仍须核验操作、字段和变更前后的行范围";
		if ("APPLICATION".equals(kind))
			reason += "，调用时还需核对应用凭据与工具权限";
		LOG.debug("预览对象策略 typeId={} sample={} rules={}", typeId, !objectId.isEmpty(), matched.size());
		return new ObjectSecurityPreviewDTO(true, matched.stream().map(i -> plan.rules().get(i).name()).toList(),
				reason, List.copyOf(plain), List.copyOf(masked), plan.searchable().stream().sorted().toList(),
				List.copyOf(operations), List.copyOf(editable));
	}

	private ObjectSecurityPreviewDTO denied(String reason) {
		return new ObjectSecurityPreviewDTO(false, List.of(), reason, List.of(), List.of(), List.of(), List.of(),
				List.of());
	}

	private AuthenticatedIdentity target(EffectiveAuthorizationDTO grant, String kind, String subject) {
		var actor = grant.identity();
		if ("USER".equals(kind) && (subject.isEmpty() || actor.subject().equals(subject)))
			return grant.permissions().contains("object:instance:read") ? actor : null;
		if (!actor.issuer().equals(directory.issuer()) || subject.isBlank()
				|| !grant.permissions().containsAll(Set.of("system:role:authorize", "system:directory:read")))
			throw forbidden();
		if ("APPLICATION".equals(kind))
			return new AuthenticatedIdentity(actor.issuer(), directory.getServiceAccountSubject(subject), subject);
		if (!"USER".equals(kind))
			throw forbidden();
		var user = directory.getUser(subject);
		if (!subject.equals(user.id()) || !user.enabled() || admission.isSuspended(actor.issuer(), subject))
			return null;
		var target = new AuthenticatedIdentity(actor.issuer(), subject, user.username());
		return provider.loadAuthorization(target)
			.permissions()
			.containsAll(Set.of("object:type:read", "object:instance:read")) ? target : null;
	}

	private Map<String, String> applications(AuthenticatedIdentity actor, ObjectSecurityDTO policy) {
		Map<String, String> clients = new HashMap<>();
		for (var rule : policy.rules()) {
			if ("APPLICATION".equals(rule.subjectKind())) {
				if (!actor.issuer().equals(directory.issuer()))
					throw forbidden();
				clients.computeIfAbsent(rule.subject(), directory::getServiceAccountSubject);
			}
		}
		return clients;
	}

	private ObjectSecurityRules rules(AuthenticatedIdentity actor) {
		return new ObjectSecurityRules(actor, directory, provider);
	}

	private ObjectTypeDefinitionDTO definition(AuthenticatedIdentity actor, String typeId, ObjectSecurityDTO policy) {
		var type = types.loadTypeSummary(actor, typeId);
		checkVersion(type.version(), policy);
		return types.definition(type, 0);
	}

	private void checkVersion(long version, ObjectSecurityDTO policy) {
		if (version != policy.typeVersion())
			throw new BusinessException(409, "OBJECT_TYPE_CHANGED", "对象类型已变化，请刷新后重试");
	}

	private BusinessException forbidden() {
		return new BusinessException(403, "OBJECT_SECURITY_DENIED", "缺少检查目标用户或样本所需的权限");
	}

}
