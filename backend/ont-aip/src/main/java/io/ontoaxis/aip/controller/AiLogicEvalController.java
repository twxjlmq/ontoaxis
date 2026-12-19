package io.ontoaxis.aip.controller;

import jakarta.validation.Valid;
import io.ontoaxis.aip.dto.AiLogicEvalDTO;
import io.ontoaxis.aip.vo.AgentEvalRunVO;
import io.ontoaxis.aip.service.impl.EvalHistoryService;
import io.ontoaxis.aip.service.impl.EvalAnalysisService;
import io.ontoaxis.aip.vo.EvalAnalysisVO;
import io.ontoaxis.core.pagination.PageRequest;
import io.ontoaxis.web.web.PageResponse;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.RequestParam;

import io.ontoaxis.aip.service.impl.AiLogicEvalService;
import io.ontoaxis.aip.vo.AiLogicEvalCaseVO;
import io.ontoaxis.aip.vo.AgentEvalRequestVO;
import io.ontoaxis.aip.vo.AiLogicEvalSaveVO;
import io.ontoaxis.aip.vo.AiLogicEvalVO;
import io.ontoaxis.aip.vo.AiLogicExperimentVO;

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
 * 管理本人的固定测试集并比较只读AI 函数的正式版本。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@RestController
@RequestMapping("/api/aip/logic/{id}/evals")
@Tag(name = "AiLogicEval", description = "AI 函数评估")
public class AiLogicEvalController {

	private final EvalHistoryService history;

	private final EvalAnalysisService analysis;

	private final CurrentIdentityProvider currentIdentityProvider;

	private final AiLogicEvalService aiLogicEvalService;

	/**
	 * @param analysis 失败分析
	 * @param history 评估历史
	 * @param currentIdentityProvider 当前主体
	 * @param aiLogicEvalService 评估集管理和执行
	 */
	public AiLogicEvalController(EvalAnalysisService analysis, EvalHistoryService history,
			CurrentIdentityProvider currentIdentityProvider, AiLogicEvalService aiLogicEvalService) {
		this.currentIdentityProvider = currentIdentityProvider;
		this.history = history;
		this.analysis = analysis;
		this.aiLogicEvalService = aiLogicEvalService;
	}

	/**
	 * @param id AI 函数标识
	 * @return 当前评估集及最近记录
	 */
	@GetMapping
	@Operation(operationId = "aipLogicEvalDetail", summary = "读取评估集")
	@RequiresPermission(value = "aip:logic:read", label = "查看 AI 函数")

	public DataResponse<AiLogicEvalVO> detail(@Parameter(description = "AI 函数标识") @PathVariable String id) {
		AiLogicEvalDTO aiLogicEval = this.aiLogicEvalService.detail(this.currentIdentityProvider.getCurrentIdentity(),
				id);
		AiLogicEvalVO response = AiLogicEvalVO.from(aiLogicEval);
		return DataResponse.success(response);
	}

	/**
	 * @param id AI 函数标识
	 * @param input 保存评估集请求
	 * @return 当前评估集及最近记录
	 */
	@PostMapping
	@Operation(operationId = "aipLogicEvalSave", summary = "保存评估集")
	@RequiresPermission(value = "aip:logic:update", label = "编辑 AI 函数")
	@PermissionDependencies("aip:logic:read")
	public DataResponse<AiLogicEvalVO> save(@Parameter(description = "AI 函数标识") @PathVariable String id,
			@Valid @RequestBody AiLogicEvalSaveVO input) {
		AiLogicEvalDTO aiLogicEval = this.aiLogicEvalService.save(this.currentIdentityProvider.getCurrentIdentity(), id,
				input.version(), input.release(), input.name().strip(),
				input.cases().stream().map(AiLogicEvalCaseVO::toDTO).toList());
		AiLogicEvalVO response = AiLogicEvalVO.from(aiLogicEval);
		return DataResponse.success(response);
	}

	/**
	 * @param id AI 函数标识
	 * @param input 运行评估集请求
	 * @return 当前评估集及最近记录
	 */
	@PostMapping("/run")
	@Operation(operationId = "aipLogicEvalRun", summary = "运行评估集")
	@RequiresPermission(value = "aip:logic:execute", label = "运行 AI 函数")
	@PermissionDependencies("aip:logic:read")
	public DataResponse<AiLogicEvalVO> runLogicEvaluation(@Parameter(description = "AI 函数标识") @PathVariable String id,
			@Valid @RequestBody AgentEvalRequestVO input) {
		AiLogicEvalDTO aiLogicEval = this.aiLogicEvalService.runLogicEvaluation(
				this.currentIdentityProvider.getCurrentIdentity(), id, input.version(), input.release(),
				input.confirmed(), input.pricePerCall(), input.caseNumber() == null ? 0 : input.caseNumber(),
				input.iterations() == null ? 1 : input.iterations(), Boolean.TRUE.equals(input.graderConfirmed()));
		AiLogicEvalVO response = AiLogicEvalVO.from(aiLogicEval);
		return DataResponse.success(response);
	}

	/**
	 * @param id AI 函数标识
	 * @param input 经用户确认的模型和指令范围
	 * @return 每个组合单独保留的运行结果
	 */
	@PostMapping("/experiments")
	@Operation(operationId = "aipLogicExperiment", summary = "运行模型与提示词组合实验")
	@RequiresPermission(value = "aip:logic:execute", label = "运行 AI 函数")
	@PermissionDependencies("aip:logic:read")
	public DataResponse<AiLogicEvalVO> experiment(@Parameter(description = "AI 函数标识") @PathVariable String id,
			@Valid @RequestBody AiLogicExperimentVO input) {
		AiLogicEvalDTO aiLogicEval = this.aiLogicEvalService.experiment(
				this.currentIdentityProvider.getCurrentIdentity(), id, input.version(), input.release(),
				input.name().strip(), input.dimensions(), input.pricePerCall(), input.iterations(), input.confirmed(),
				Boolean.TRUE.equals(input.graderConfirmed()));
		AiLogicEvalVO response = AiLogicEvalVO.from(aiLogicEval);
		return DataResponse.success(response);
	}

	/**
	 * @param id 目标标识
	 * @param runId 可选运行标识
	 * @param page 分页参数
	 * @return 本人目标的评估历史
	 */
	@GetMapping("/runs")
	@Operation(operationId = "aipAiLogicEvalHistory", summary = "查询 AI 函数评估历史")
	@RequiresPermission(value = "aip:logic:read", label = "查看 AI 函数")
	public PageResponse<AgentEvalRunVO> history(@Parameter(description = "目标标识") @PathVariable String id,
			@Parameter(description = "运行标识") @RequestParam(defaultValue = "") String runId,
			@Valid @ModelAttribute PageRequest page) {
		var rows = this.history.list(this.currentIdentityProvider.getCurrentIdentity(), id, true, runId, page.getPage(),
				page.getPageSize());
		return PageResponse.success(rows.items().stream().map(AgentEvalRunVO::from).toList(), rows.total(), page);
	}

	/**
	 * @param id 被测目标标识
	 * @param body 模型和已确认的运行
	 * @return 只读排查建议
	 */
	@PostMapping("/analyze")
	@Operation(operationId = "aipAiLogicEvalAnalyze", summary = "分析 AI 函数评估失败")
	@RequiresPermission(value = "aip:logic:execute", label = "运行 AI 函数")
	@PermissionDependencies("aip:logic:read")
	public DataResponse<String> analyze(@Parameter(description = "被测目标标识") @PathVariable String id,
			@Valid @RequestBody EvalAnalysisVO body) {
		String analysis = this.analysis.analyze(this.currentIdentityProvider.getCurrentIdentity(), id, true,
				body.runId(), body.providerId(), body.providerVersion(), body.model(), body.confirmed());
		return DataResponse.success(analysis);
	}

}
