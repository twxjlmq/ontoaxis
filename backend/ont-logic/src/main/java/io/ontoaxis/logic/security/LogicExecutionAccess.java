package io.ontoaxis.logic.security;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.List;
import java.util.Set;

import io.ontoaxis.core.dto.EffectiveAuthorizationDTO;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.security.authorization.AuthorizationDataProvider;
import io.ontoaxis.core.security.authorization.AuthorizationService;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.core.security.identity.RoleAdmissionLookup;
import io.ontoaxis.core.util.SafeLogger;
import io.ontoaxis.logic.dto.LogicDefinitionDTO;

import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestContextHolder;

/**
 * 为页面及内部函数调用统一复核权限，记录实际参与判定的授权快照指纹。 对象集合另需类型及实例读取权限，定义和历史使用独立的负责人过滤。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Component
public class LogicExecutionAccess {

	private static final SafeLogger LOG = SafeLogger.getLogger(LogicExecutionAccess.class);

	private static final Set<String> REQUIRED = Set.of("logic:function:read", "logic:function:execute");

	private final RoleAdmissionLookup roleAdmissionLookup;

	private final AuthorizationDataProvider authorizationDataProvider;

	private final AuthorizationService authorizationService;

	/**
	 * @param roleAdmissionLookup 账号准入状态
	 * @param authorizationDataProvider 有效权限读取契约
	 * @param authorizationService 请求级授权，包含令牌限定的权限
	 */
	public LogicExecutionAccess(RoleAdmissionLookup roleAdmissionLookup,
			AuthorizationDataProvider authorizationDataProvider, AuthorizationService authorizationService) {
		this.authorizationService = authorizationService;
		this.roleAdmissionLookup = roleAdmissionLookup;
		this.authorizationDataProvider = authorizationDataProvider;
	}

	/**
	 * @param actor 执行人
	 * @return 负责人规则版本与当时角色、有效权限的稳定摘要
	 */
	public String requireExecution(AuthenticatedIdentity actor) {
		return fingerprint(grant(actor));
	}

	/**
	 * 集合统计也必须具备对象浏览器的实时读取权限。
	 * @param grant 入口已核实身份与函数权限的授权结果
	 * @param definition 固定版本或试算定义
	 * @return 同一份授权的运行摘要指纹
	 */
	public String policy(EffectiveAuthorizationDTO grant, LogicDefinitionDTO definition) {
		if (definition.inputs().stream().anyMatch(input -> "OBJECT_SET".equals(input.type()))
				&& !grant.permissions().containsAll(Set.of("object:type:read", "object:instance:read")))
			throw denied();
		return fingerprint(grant);
	}

	/**
	 * @param actor 当前执行人
	 * @return 在当前请求或任务中可用的函数权限
	 */
	public EffectiveAuthorizationDTO grant(AuthenticatedIdentity actor) {
		EffectiveAuthorizationDTO grant;
		if (RequestContextHolder.getRequestAttributes() != null) {
			grant = this.authorizationService.currentAuthorization();
		}
		else {
			if (this.roleAdmissionLookup.isSuspended(actor.issuer(), actor.subject()))
				throw denied();
			grant = this.authorizationDataProvider.loadAuthorization(actor);
		}
		if (!grant.identity().issuer().equals(actor.issuer()) || !grant.identity().subject().equals(actor.subject())
				|| !grant.permissions().containsAll(REQUIRED))
			throw denied();
		return grant;
	}

	/**
	 * @param grant 生效的角色与权限
	 * @return 运行记录的授权摘要
	 */
	private String fingerprint(EffectiveAuthorizationDTO grant) {
		try {
			MessageDigest digest = MessageDigest.getInstance("SHA-256");
			for (Set<String> group : List.of(grant.roles(), grant.permissions())) {
				for (String code : group.stream().sorted().toList()) {
					digest.update(code.getBytes(StandardCharsets.UTF_8));
					digest.update((byte) 0);
				}
				digest.update((byte) 0);
			}
			return "owner-v1-" + HexFormat.of().formatHex(digest.digest());
		}
		catch (NoSuchAlgorithmException failure) {
			throw new IllegalStateException("缺少 SHA-256 摘要支持", failure);
		}
	}

	/**
	 * @return 统一的执行权限错误
	 */
	private BusinessException denied() {
		LOG.warn("当前身份无法执行函数");
		return new BusinessException(403, "LOGIC_EXECUTION_DENIED", "没有执行函数的权限");
	}

}
