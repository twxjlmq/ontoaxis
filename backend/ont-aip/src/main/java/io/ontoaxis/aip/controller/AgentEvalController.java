package io.ontoaxis.aip.controller;

import jakarta.validation.Valid;
import io.ontoaxis.aip.dto.AgentEvalDTO;
import io.ontoaxis.aip.vo.AgentEvalRunVO;
import io.ontoaxis.aip.service.impl.EvalHistoryService;
import io.ontoaxis.aip.service.impl.EvalAnalysisService;
import io.ontoaxis.aip.vo.EvalAnalysisVO;
import io.ontoaxis.core.pagination.PageRequest;
import io.ontoaxis.web.web.PageResponse;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.RequestParam;

import io.ontoaxis.aip.service.impl.AgentEvalService;
import io.ontoaxis.aip.vo.AgentEvalCaseVO;
import io.ontoaxis.aip.vo.AgentEvalRequestVO;
import io.ontoaxis.aip.vo.AgentEvalSaveVO;
import io.ontoaxis.aip.vo.AgentEvalVO;
import io.ontoaxis.core.security.identity.CurrentIdentityProvider;
import io.ontoaxis.core.security.permission.PermissionDependencies;
import io.ontoaxis.core.security.permission.RequiresPermission;
import io.ontoaxis.web.web.DataResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 管理本人的固定测试集并比较只读助手的正式版本。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@RestController
@RequestMapping("/api/aip/agent/{id}/evals")
@Tag(name = "AgentEval", description = "助手评估")
public class AgentEvalController {

	private final EvalHistoryService history;

	private final EvalAnalysisService analysis;

	private final CurrentIdentityProvider currentIdentityProvider;

	private final AgentEvalService agentEvalService;

	/**
	 * @param analysis 失败分析
	 * @param history 评估历史
	 * @param currentIdentityProvider 当前主体
	 * @param agentEvalService 评估集管理和执行
	 */
	public AgentEvalController(EvalAnalysisService analysis, EvalHistoryService history,
			CurrentIdentityProvider currentIdentityProvider, AgentEvalService agentEvalService) {
		this.currentIdentityProvider = currentIdentityProvider;
		this.history = history;
		this.analysis = analysis;
		this.agentEvalService = agentEvalService;
	}

	/**
	 * @param id 助手标识
	 * @return 当前评估集及最近记录
	 */
	@GetMapping
	@Operation(operationId = "aipAgentEvalDetail", summary = "读取评估集")
	@RequiresPermission(value = "aip:agent:read", label = "查看助手")

	public DataResponse<AgentEvalVO> detail(@Parameter(description = "助手标识") @PathVariable String id) {
		AgentEvalDTO agentEval = this.agentEvalService.detail(this.currentIdentityProvider.getCurrentIdentity(), id);
		AgentEvalVO response = AgentEvalVO.from(agentEval);
		return DataResponse.success(response);
	}

	/**
	 * @param id 助手标识
	 * @param input 保存评估集请求
	 * @return 当前评估集及最近记录
	 */
	@PostMapping
	@Operation(operationId = "aipAgentEvalSave", summary = "保存评估集")
	@RequiresPermission(value = "aip:agent:update", label = "编辑助手")
	@PermissionDependencies("aip:agent:read")
	public DataResponse<AgentEvalVO> save(@Parameter(description = "助手标识") @PathVariable String id,
			@Valid @RequestBody AgentEvalSaveVO input) {
		AgentEvalDTO agentEval = this.agentEvalService.save(this.currentIdentityProvider.getCurrentIdentity(), id,
				input.version(), input.name().strip(), input.cases().stream().map(AgentEvalCaseVO::toDTO).toList());
		AgentEvalVO response = AgentEvalVO.from(agentEval);
		return DataResponse.success(response);
	}

	/**
	 * @param id 助手标识
	 * @param input 运行评估集请求
	 * @return 当前评估集及最近记录
	 */
	@PostMapping("/run")
	@Operation(operationId = "aipAgentEvalRun", summary = "运行评估集")
	@RequiresPermission(value = "aip:agent:execute", label = "运行助手")
	@PermissionDependencies({ "aip:agent:read", "system:llm-provider:execute" })
	public DataResponse<AgentEvalVO> runAgentEvaluation(@Parameter(description = "助手标识") @PathVariable String id,
			@Valid @RequestBody AgentEvalRequestVO input) {
		AgentEvalDTO agentEval = this.agentEvalService.runAgentEvaluation(
				this.currentIdentityProvider.getCurrentIdentity(), id, input.version(), input.release(),
				input.confirmed(), input.pricePerCall(), input.caseNumber() == null ? 0 : input.caseNumber(),
				input.iterations() == null ? 1 : input.iterations(), Boolean.TRUE.equals(input.graderConfirmed()));
		AgentEvalVO response = AgentEvalVO.from(agentEval);
		return DataResponse.success(response);
	}

	/**
	 * @param id 目标标识
	 * @param runId 可选运行标识
	 * @param page 分页参数
	 * @return 本人目标的评估历史
	 */
	@GetMapping("/runs")
	@Operation(operationId = "aipAgentEvalHistory", summary = "查询助手评估历史")
	@RequiresPermission(value = "aip:agent:read", label = "查看助手")
	public PageResponse<AgentEvalRunVO> history(@Parameter(description = "目标标识") @PathVariable String id,
			@Parameter(description = "运行标识") @RequestParam(defaultValue = "") String runId,
			@Valid @ModelAttribute PageRequest page) {
		var rows = this.history.list(this.currentIdentityProvider.getCurrentIdentity(), id, false, runId,
				page.getPage(), page.getPageSize());
		return PageResponse.success(rows.items().stream().map(AgentEvalRunVO::from).toList(), rows.total(), page);
	}

	/**
	 * @param id 被测目标标识
	 * @param body 模型和已确认的运行
	 * @return 只读排查建议
	 */
	@PostMapping("/analyze")
	@Operation(operationId = "aipAgentEvalAnalyze", summary = "分析助手评估失败")
	@RequiresPermission(value = "aip:agent:execute", label = "运行助手")
	@PermissionDependencies("aip:agent:read")
	public DataResponse<String> analyze(@Parameter(description = "被测目标标识") @PathVariable String id,
			@Valid @RequestBody EvalAnalysisVO body) {
		String analysis = this.analysis.analyze(this.currentIdentityProvider.getCurrentIdentity(), id, false,
				body.runId(), body.providerId(), body.providerVersion(), body.model(), body.confirmed());
		return DataResponse.success(analysis);
	}

}
