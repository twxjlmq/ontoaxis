package io.ontoaxis.aip.controller;

import jakarta.validation.Valid;
import java.util.List;
import io.ontoaxis.aip.dto.AgentTraceDTO;
import io.ontoaxis.aip.dto.AiLogicResultDTO;
import io.ontoaxis.aip.vo.AiLogicEditVO;
import io.ontoaxis.aip.vo.AiLogicCommitVO;
import io.ontoaxis.core.exception.BusinessException;

import io.ontoaxis.aip.service.impl.AiLogicRunService;
import io.ontoaxis.aip.service.impl.AiLogicTraceService;
import io.ontoaxis.aip.vo.AgentTraceVO;
import io.ontoaxis.aip.vo.AiLogicResultVO;
import io.ontoaxis.aip.vo.AiLogicRunSummaryVO;
import io.ontoaxis.aip.vo.AiLogicRunVO;
import io.ontoaxis.core.pagination.PageRequest;
import io.ontoaxis.core.security.identity.CurrentIdentityProvider;
import io.ontoaxis.core.security.permission.PermissionDependencies;
import io.ontoaxis.core.security.permission.RequiresPermission;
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
import org.springframework.web.bind.annotation.RestController;

/**
 * 运行 AI 函数并展示逐步调试结果。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@RestController
@RequestMapping("/api/aip/logic")
@Tag(name = "AiLogicRun", description = "AI 函数执行")
public class AiLogicRunController {

	private final CurrentIdentityProvider currentIdentityProvider;

	private final AiLogicRunService aiLogicRunService;

	private final AiLogicTraceService aiLogicTraceService;

	/**
	 * @param currentIdentityProvider 登录主体
	 * @param aiLogicRunService AI 函数执行
	 * @param aiLogicTraceService 运行与调试历史
	 */
	public AiLogicRunController(CurrentIdentityProvider currentIdentityProvider, AiLogicRunService aiLogicRunService,
			AiLogicTraceService aiLogicTraceService) {
		this.aiLogicTraceService = aiLogicTraceService;
		this.currentIdentityProvider = currentIdentityProvider;
		this.aiLogicRunService = aiLogicRunService;
	}

	/**
	 * @param id 函数标识
	 * @param body 指定修订、试跑配置及本次外发确认
	 * @return 执行结果
	 */
	@PostMapping("/{id}/run")
	@Operation(operationId = "aipLogicRun", summary = "试跑或运行已发布的 AI 函数")
	@RequiresPermission(value = "aip:logic:execute", label = "运行 AI 函数")
	@PermissionDependencies("aip:logic:read")
	public DataResponse<AiLogicResultVO> runLogicFunction(@Parameter(description = "函数标识") @PathVariable String id,
			@Valid @RequestBody AiLogicRunVO body) {
		if (Boolean.TRUE.equals(body.prepareCommit())) {
			if (body.definition() != null)
				throw new BusinessException(422, "AI_LOGIC_CONFIRM", "提交预览不能包含临时配置");
			AiLogicResultDTO aiLogicResult = this.aiLogicRunService.prepare(
					this.currentIdentityProvider.getCurrentIdentity(), id, body.release(), body.inputs(),
					body.confirmed(), body.requestId());
			AiLogicResultVO response = AiLogicResultVO.from(aiLogicResult);
			return DataResponse.success(response);
		}
		var result = this.aiLogicRunService.runLogicFunction(this.currentIdentityProvider.getCurrentIdentity(), id,
				body.release(), body.definition() == null ? null : body.definition().toDTO(), body.inputs(),
				body.confirmed(), body.requestId());
		return DataResponse.success(AiLogicResultVO.from(result));
	}

	/**
	 * @param id 函数标识
	 * @param body 预览凭据与确认信息
	 * @return 正式生效的编辑
	 */
	@PostMapping("/{id}/commit")
	@Operation(operationId = "aipLogicCommit", summary = "确认并提交已预览的本体编辑")
	@RequiresPermission(value = "aip:logic:execute", label = "运行 AI 函数")
	@PermissionDependencies("aip:logic:read")
	public DataResponse<List<AiLogicEditVO>> commit(@Parameter(description = "函数标识") @PathVariable String id,
			@Valid @RequestBody AiLogicCommitVO body) {
		return DataResponse.success(
				this.aiLogicRunService
					.commit(this.currentIdentityProvider.getCurrentIdentity(), id, body.release(), body.requestId(),
							body.commitToken(), body.confirmed())
					.stream()
					.map(AiLogicEditVO::from)
					.toList());
	}

	/**
	 * @param id 函数标识
	 * @param page 页码和每页条数
	 * @return 本人运行历史
	 */
	@GetMapping("/{id}/runs")
	@Operation(operationId = "aipLogicRuns", summary = "分页查看 AI 函数运行历史")
	@RequiresPermission(value = "aip:logic:read", label = "查看 AI 函数")
	public PageResponse<AiLogicRunSummaryVO> list(@Parameter(description = "函数标识") @PathVariable String id,
			@Valid @ModelAttribute PageRequest page) {
		var result = this.aiLogicTraceService.list(this.currentIdentityProvider.getCurrentIdentity(), id,
				page.getPage(), page.getPageSize());
		return PageResponse.success(result.items().stream().map(AiLogicRunSummaryVO::from).toList(), result.total(),
				page);
	}

	/**
	 * @param id 函数标识
	 * @param requestId 本次运行的请求标识
	 * @return 节点轨迹和诊断信息
	 */
	@GetMapping("/{id}/runs/{requestId}/trace")
	@Operation(operationId = "aipLogicTrace", summary = "查看 AI 函数运行节点轨迹")
	@RequiresPermission(value = "aip:logic:read", label = "查看 AI 函数")
	public DataResponse<AgentTraceVO> trace(@Parameter(description = "函数标识") @PathVariable String id,
			@Parameter(description = "请求标识") @PathVariable String requestId) {
		AgentTraceDTO agentTrace = this.aiLogicTraceService.trace(this.currentIdentityProvider.getCurrentIdentity(), id,
				requestId);
		AgentTraceVO response = AgentTraceVO.from(agentTrace);
		return DataResponse.success(response);
	}

}
