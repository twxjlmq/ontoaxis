package io.ontoaxis.mcp.integration;

import java.util.Map;
import io.ontoaxis.mcp.McpMachineScope;
import io.ontoaxis.mcp.McpToolCatalog;
import io.ontoaxis.mcp.McpTool;
import io.ontoaxis.mcp.config.McpRequestFilter;
import tools.jackson.databind.json.JsonMapper;

import jakarta.servlet.DispatcherType;

import io.ontoaxis.access.security.CredentialScopes;
import io.ontoaxis.access.security.ExternalAuthentication;
import io.ontoaxis.access.service.CredentialService;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.security.authorization.AuthorizationService;
import io.ontoaxis.core.util.SafeLogger;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

/**
 * MCP 工具发现与调用的可信入口。只允许当前无状态 HTTP 请求上的外部认证快照， 不以浏览器会话、异步任务身份或未经令牌范围裁剪的用户授权替代。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Component
@ConditionalOnProperty(name = "spring.ai.mcp.server.enabled", havingValue = "true")
public class McpCallerAccess {

	private static final SafeLogger LOG = SafeLogger.getLogger(McpCallerAccess.class);

	private static final JsonMapper JSON = new JsonMapper();

	private final McpToolCatalog catalog;

	private final McpMachineScope machineScope;

	private final CredentialService credentialService;

	private final AuthorizationService authorizationService;

	/**
	 * @param catalog 工具权限与处理方法
	 * @param machineScope 机器身份的业务范围
	 * @param credentialService 复核凭据版本和状态，登记实际使用
	 * @param authorizationService 已与凭据委派范围取交集的授权快照
	 */
	public McpCallerAccess(CredentialService credentialService, AuthorizationService authorizationService,
			McpToolCatalog catalog, McpMachineScope machineScope) {
		this.catalog = catalog;
		this.machineScope = machineScope;
		this.credentialService = credentialService;
		this.authorizationService = authorizationService;
	}

	/**
	 * @param name 服务端注册的工具名
	 * @return 目录是否可见，不登记使用
	 */
	public boolean visible(String name) {
		var tool = catalog.find(name);
		var external = caller();
		return tool != null && external != null && permitted(external, tool);
	}

	private boolean permitted(ExternalAuthentication external, McpTool tool) {
		var credential = external.credential();
		var required = tool.permissions();
		if (!external.authorization().permissions().containsAll(required) || !credential.scopes().containsAll(required))
			return false;
		if (credential.clientId() == null)
			return true;
		return CredentialScopes.machineCodes().containsAll(required) && credential.tools().contains(tool.name())
				&& !tool.resources().isEmpty()
				&& tool.resources().stream().allMatch(bound -> bound.visible(credential.resources()));
	}

	/**
	 * 在实际调用时重新核验凭据，直至结果编码结束均保持原调用身份。日志不含参数、密钥及结果。
	 * @param name 服务端工具名
	 * @param arguments 工具输入
	 * @return 有大小限制的 UTF-8 响应
	 */
	public byte[] invoke(String name, Map<String, Object> arguments) {
		var tool = catalog.find(name);
		var external = caller();
		if (tool == null || external == null)
			throw forbidden();
		var credential = external.credential();
		var actor = external.getPrincipal();
		long start = System.nanoTime();
		String status = "DENIED";
		try {
			if (!permitted(external, tool))
				throw forbidden();
			credentialService.recordUse(credential, actor);
			status = "FAILED";
			var resources = credential.resources();
			byte[] result = credential.clientId() == null ? encode(tool.execute(actor, arguments, null)) : machineScope
				.call(credential.clientId(), resources, () -> encode(tool.execute(actor, arguments, resources)));
			status = "SUCCESS";
			return result;
		}
		catch (BusinessException ex) {
			if (ex.status() == 403 || ex.status() == 404 || ex.status() == 401)
				status = "DENIED";
			throw ex;
		}
		finally {
			credentialService.recordMcpCall(credential, actor, name, status, (System.nanoTime() - start) / 1_000_000);
		}
	}

	private byte[] encode(Object data) {
		var bytes = JSON.writeValueAsBytes(data);
		if (bytes.length > 65536)
			throw new BusinessException(422, "MCP_RESULT_LIMIT", "请缩小查询范围");
		return bytes;
	}

	private BusinessException forbidden() {
		LOG.debug("MCP 工具调用缺少外部身份或必要授权");
		return new BusinessException(403, "MCP_ACCESS_DENIED", "当前凭据无权调用该工具");
	}

	private ExternalAuthentication caller() {
		if (!(RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attributes)
				|| !(SecurityContextHolder.getContext().getAuthentication() instanceof ExternalAuthentication external)
				|| !external.isAuthenticated())
			return null;
		var request = attributes.getRequest();
		if (request.getDispatcherType() != DispatcherType.REQUEST || request.isAsyncStarted()
				|| !"POST".equals(request.getMethod()) || request.getHeader("Origin") != null
				|| !McpRequestFilter.endpoint(request))
			return null;
		var grant = this.authorizationService.currentAuthorization();
		return grant.equals(external.authorization()) && grant.identity().equals(external.getPrincipal()) ? external
				: null;
	}

}
