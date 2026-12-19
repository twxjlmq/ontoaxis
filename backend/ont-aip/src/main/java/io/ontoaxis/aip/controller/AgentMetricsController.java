package io.ontoaxis.aip.controller;

import jakarta.validation.Valid;

import io.ontoaxis.aip.dto.AgentMetricsDTO;
import io.ontoaxis.aip.dto.AgentTraceDTO;
import io.ontoaxis.aip.dto.ChatDetailDTO;
import io.ontoaxis.aip.service.impl.AgentRunStorageService;
import io.ontoaxis.aip.vo.AgentFeedbackVO;
import io.ontoaxis.aip.vo.AgentHandoffVO;
import io.ontoaxis.aip.vo.AgentMetricsVO;
import io.ontoaxis.aip.vo.AgentRunSummaryVO;
import io.ontoaxis.aip.vo.AgentSessionVO;
import io.ontoaxis.aip.vo.AgentSessionTurnVO;
import io.ontoaxis.aip.vo.AgentForgetVO;
import io.ontoaxis.aip.vo.AgentTraceVO;
import io.ontoaxis.aip.vo.ChatDetailVO;
import io.ontoaxis.core.pagination.PageRequest;
import io.ontoaxis.core.security.identity.CurrentIdentityProvider;
import io.ontoaxis.core.security.permission.PermissionDependencies;
import io.ontoaxis.core.security.permission.RequiresPermission;
import io.ontoaxis.web.web.BaseResponse;
import io.ontoaxis.web.web.DataResponse;
import io.ontoaxis.web.web.PageResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 个人助手的调用摘要、统计及答复后续处理。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@RestController
@RequestMapping("/api/aip/agent/{id}")
@Tag(name = "AgentMetrics", description = "助手监控与答复反馈")
public class AgentMetricsController {

	private final CurrentIdentityProvider currentIdentityProvider;

	private final AgentRunStorageService agentRunStorageService;

	/**
	 * @param currentIdentityProvider 请求身份
	 * @param agentRunStorageService 本人助手运行与反馈
	 */
	public AgentMetricsController(CurrentIdentityProvider currentIdentityProvider,
			AgentRunStorageService agentRunStorageService) {
		this.currentIdentityProvider = currentIdentityProvider;
		this.agentRunStorageService = agentRunStorageService;
	}

	/**
	 * @param id 本人助手
	 * @return 正式调用统计
	 */
	@GetMapping("/metrics")
	@Operation(operationId = "aipAgentMetrics", summary = "查看发布助手的调用和反馈统计")
	@RequiresPermission(value = "aip:agent:read", label = "查看助手")
	public DataResponse<AgentMetricsVO> metrics(@Parameter(description = "助手标识") @PathVariable String id) {
		AgentMetricsDTO agentMetrics = this.agentRunStorageService
			.metrics(this.currentIdentityProvider.getCurrentIdentity(), id);
		AgentMetricsVO response = AgentMetricsVO.from(agentMetrics);
		return DataResponse.success(response);
	}

	/**
	 * @param id 本人助手
	 * @param page 页码和数量
	 * @return 含试聊的运行摘要
	 */
	@GetMapping("/runs")
	@Operation(operationId = "aipAgentRuns", summary = "分页查看助手运行与步骤摘要")
	@RequiresPermission(value = "aip:agent:read", label = "查看助手")
	public PageResponse<AgentRunSummaryVO> list(@Parameter(description = "助手标识") @PathVariable String id,
			@Valid @ModelAttribute PageRequest page) {
		var result = this.agentRunStorageService.list(this.currentIdentityProvider.getCurrentIdentity(), id,
				page.getPage(), page.getPageSize());
		return PageResponse.success(result.items().stream().map(AgentRunSummaryVO::from).toList(), result.total(),
				page);
	}

	/**
	 * 按运行记录授权查看一次调用的诊断轨迹。
	 * @param id 本人助手
	 * @param requestId 请求标识
	 * @return 按真实开始顺序排列的执行段
	 */
	@GetMapping("/runs/{requestId}/trace")
	@Operation(operationId = "aipAgentTrace", summary = "查看单次助手调用的执行轨迹")
	@RequiresPermission(value = "aip:agent:read", label = "查看助手")
	public DataResponse<AgentTraceVO> trace(@Parameter(description = "助手标识") @PathVariable String id,
			@Parameter(description = "运行请求标识") @PathVariable String requestId) {
		AgentTraceDTO agentTrace = this.agentRunStorageService.trace(this.currentIdentityProvider.getCurrentIdentity(),
				id, requestId);
		AgentTraceVO response = AgentTraceVO.from(agentTrace);
		return DataResponse.success(response);
	}

	/**
	 * @param id 本人助手
	 * @param release 指定正式发布版本
	 * @param page 分页条件
	 * @return 当前使用人的会话目录
	 */
	@GetMapping("/sessions")
	@Operation(operationId = "aipAgentSessions", summary = "列出指定助手版本的本人会话")
	@RequiresPermission(value = "aip:agent:read", label = "查看助手")
	public PageResponse<AgentSessionVO> sessions(@Parameter(description = "助手标识") @PathVariable String id,
			@Parameter(description = "正式发布版本") @RequestParam long release, @Valid @ModelAttribute PageRequest page) {
		var result = this.agentRunStorageService.sessions(this.currentIdentityProvider.getCurrentIdentity(), id,
				release, page.getPage(), page.getPageSize());
		return PageResponse.success(result.items().stream().map(AgentSessionVO::from).toList(), result.total(), page);
	}

	/**
	 * @param id 本人助手
	 * @param sessionId 正式对话
	 * @param release 指定正式发布版本
	 * @param page 分页条件
	 * @return 当前仍可查看的本人问答记录
	 */
	@GetMapping("/sessions/{sessionId}")
	@Operation(operationId = "aipAgentSessionTurns", summary = "按时间倒序恢复本人留存的问答")
	@RequiresPermission(value = "aip:agent:execute", label = "运行助手")
	@PermissionDependencies({ "aip:agent:read", "system:llm-provider:execute" })
	public PageResponse<AgentSessionTurnVO> turns(@Parameter(description = "助手标识") @PathVariable String id,
			@Parameter(description = "会话标识") @PathVariable String sessionId,
			@Parameter(description = "正式发布版本") @RequestParam long release, @Valid @ModelAttribute PageRequest page) {
		var result = this.agentRunStorageService.turns(this.currentIdentityProvider.getCurrentIdentity(), id, release,
				sessionId, page.getPage(), page.getPageSize());
		return PageResponse.success(result.items().stream().map(AgentSessionTurnVO::from).toList(), result.total(),
				page);
	}

	/**
	 * @param id 本人助手
	 * @param body 已发布版本与会话
	 * @return 清除结果
	 */
	@PostMapping("/forget")
	@Operation(operationId = "aipAgentForget", summary = "清除指定版本会话的留存正文")
	@RequiresPermission(value = "aip:agent:update", label = "编辑助手")
	@PermissionDependencies({ "aip:agent:read" })
	public BaseResponse forget(@Parameter(description = "助手标识") @PathVariable String id,
			@Valid @RequestBody AgentForgetVO body) {
		this.agentRunStorageService.forget(this.currentIdentityProvider.getCurrentIdentity(), id, body.release(),
				body.sessionId());
		return BaseResponse.success();
	}

	/**
	 * @param id 本人助手
	 * @param body 答复标识和反馈
	 * @return 处理结果
	 */
	@PostMapping("/feedback")
	@Operation(operationId = "aipAgentFeedback", summary = "评价助手的正式答复")
	@RequiresPermission(value = "aip:agent:execute", label = "运行助手")
	@PermissionDependencies({ "aip:agent:read", "system:llm-provider:execute" })
	public BaseResponse feedback(@Parameter(description = "助手标识") @PathVariable String id,
			@Valid @RequestBody AgentFeedbackVO body) {
		this.agentRunStorageService.feedback(this.currentIdentityProvider.getCurrentIdentity(), id, body.requestId(),
				body.helpful());
		return BaseResponse.success();
	}

	/**
	 * @param id 本人助手
	 * @param body 生成建议的正式请求标识
	 * @return 后续核对使用的会话，不执行变更
	 */
	@PostMapping("/handoff")
	@Operation(operationId = "aipAgentHandoff", summary = "将助手动作建议转入会话供人工核对")
	@RequiresPermission(value = "aip:agent:execute", label = "运行助手")
	@PermissionDependencies({ "aip:agent:read", "system:llm-provider:execute", "aip:chat:create", "aip:chat:read",
			"aip:chat:execute", "object:action:read", "object:action:execute", "object:type:read",
			"object:instance:read", "object:link:read" })
	public DataResponse<ChatDetailVO> handoff(@Parameter(description = "助手标识") @PathVariable String id,
			@Valid @RequestBody AgentHandoffVO body) {
		ChatDetailDTO chatDetail = this.agentRunStorageService
			.handoff(this.currentIdentityProvider.getCurrentIdentity(), id, body.requestId());
		ChatDetailVO response = ChatDetailVO.from(chatDetail);
		return DataResponse.success(response);
	}

}
