package io.ontoaxis.aip.service.impl;

import io.ontoaxis.aip.dto.McpConfirmationDTO;
import io.ontoaxis.aip.dto.McpConfirmationDetailDTO;
import io.ontoaxis.aip.dto.McpConfirmationStatusDTO;
import io.ontoaxis.aip.repository.impl.JooqMcpConfirmationRepository;
import io.ontoaxis.mcp.service.McpPersonalAccess;
import io.ontoaxis.aip.integration.mcp.ActionTools;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.pagination.AccessPage;
import io.ontoaxis.core.pagination.PageRequest;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.core.util.SafeLogger;
import io.ontoaxis.object.dto.ActionRequestDTO;
import io.ontoaxis.object.service.ActionExecutionService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

/**
 * 外部调用仅发起限时确认请求，动作提交入口只开放给本人的交互会话。 动作审批、版本检查和幂等写入继续由对象模块负责。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Service
public class McpConfirmationService {

	private static final SafeLogger LOG = SafeLogger.getLogger(McpConfirmationService.class);

	private final JooqMcpConfirmationRepository repository;

	private final ActionExecutionService actions;

	private final McpPersonalAccess access;

	/** 注入确认请求仓储、对象动作服务和令牌核验入口。 */
	public McpConfirmationService(JooqMcpConfirmationRepository repository, ActionExecutionService actions,
			McpPersonalAccess access) {
		this.repository = repository;
		this.actions = actions;
		this.access = access;
	}

	/** 同一令牌和请求重试只返回状态，绝不将调用方参数当作确认依据。 */
	@Transactional
	public McpConfirmationStatusDTO request(AuthenticatedIdentity actor, String actionId, ActionRequestDTO request) {
		var token = access.current(actor, ActionTools.EXECUTE);
		var result = repository.replay(actor, token, actionId, request).orElseGet(() -> {
			var definition = actions.requireDefinition(actor, actionId, request.version());
			actions.preview(actor, actionId, request);
			return repository.issue(actor, token, actionId, request, definition)
				.or(() -> repository.replay(actor, token, actionId, request))
				.orElseThrow(() -> new BusinessException(409, "MCP_CONFIRMATION_CONFLICT", "请求状态已变化，请稍后重试"));
		});
		if ("SUBMITTED".equals(result.status()))
			result = new McpConfirmationStatusDTO(result.id(),
					actions.approvalStatus(actor, actionId, request.version(), result.id()));
		LOG.info("核对 MCP 动作请求 confirmationId={} actionId={} status={}", result.id(), actionId, result.status());
		return result;
	}

	/** 分页查询本人的待确认清单。 */
	@Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
	public AccessPage<McpConfirmationDTO> list(AuthenticatedIdentity actor, int page, int size) {
		PageRequest.validateSearch("", page, size);
		return repository.list(actor, page, size);
	}

	/** 只返回重新通过动作预检的现场预览，不存储对象原值。 */
	@Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
	public McpConfirmationDetailDTO detail(AuthenticatedIdentity actor, String id) {
		var row = repository.pending(actor, id, false);
		var preview = actions.preview(actor, row.confirmation().actionId(), row.request());
		LOG.debug("预览 MCP 动作确认请求 confirmationId={}", id);
		return new McpConfirmationDetailDTO(row.confirmation(), row.request(), preview);
	}

	/** 拒绝后不能重新发起相同请求，令牌失效时仍可拒绝。 */
	@Transactional
	public McpConfirmationStatusDTO reject(AuthenticatedIdentity actor, String id) {
		repository.decide(actor, id, false);
		LOG.info("拒绝 MCP 动作请求 confirmationId={}", id);
		return new McpConfirmationStatusDTO(id, "REJECTED");
	}

	/** 原令牌与确认行锁定至动作写入或新建审批完成，任一步失败回滚领取状态。 */
	@Transactional
	public McpConfirmationStatusDTO confirm(AuthenticatedIdentity actor, String id) {
		var pending = repository.pending(actor, id, true);
		access.recheck(actor, pending.token(), ActionTools.EXECUTE);
		repository.decide(actor, id, true);
		// 复用可由外层事务统一管理失败与重试的动作入口，避免独立失败记录和已领取请求死锁。
		var run = actions.submitAutomated(actor, pending.confirmation().actionId(), pending.request());
		LOG.info("本人确认 MCP 动作 confirmationId={} status={}", id, run.status());
		return new McpConfirmationStatusDTO(id, run.status());
	}

}
