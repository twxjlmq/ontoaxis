package io.ontoaxis.aip.controller;

import jakarta.validation.Valid;

import io.ontoaxis.aip.dto.EvalSuiteDTO;
import io.ontoaxis.aip.dto.EvalSuiteRunDTO;
import io.ontoaxis.aip.service.impl.EvalFunctionSuggestionService;
import io.ontoaxis.aip.service.impl.EvalSuggestionService;
import io.ontoaxis.aip.service.impl.EvalSuiteService;
import io.ontoaxis.aip.service.impl.EvalSuiteStorageService;
import io.ontoaxis.aip.vo.EvalFunctionRequestVO;
import io.ontoaxis.aip.vo.EvalSuggestionRequestVO;
import io.ontoaxis.aip.vo.EvalSuggestionsVO;
import io.ontoaxis.aip.vo.EvalSuiteDeleteVO;
import io.ontoaxis.aip.vo.EvalSuiteExecutionVO;
import io.ontoaxis.aip.vo.EvalSuiteRunVO;
import io.ontoaxis.aip.vo.EvalSuiteSaveVO;
import io.ontoaxis.aip.vo.EvalSuiteSummaryVO;
import io.ontoaxis.aip.vo.EvalSuiteVO;
import io.ontoaxis.core.pagination.PageRequest;
import io.ontoaxis.core.security.identity.CurrentIdentityProvider;
import io.ontoaxis.core.security.permission.PermissionDependencies;
import io.ontoaxis.core.security.permission.RequiresPermission;
import io.ontoaxis.logic.dto.LogicDefinitionDTO;
import io.ontoaxis.logic.vo.LogicDefinitionVO;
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
 * 多目标评估入口沿用独立评估菜单授权，服务按每个目标复核读写和执行权限。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@RestController
@RequestMapping("/api/aip/evals/suites")
@Tag(name = "EvalSuite", description = "多目标评估套件")
public class EvalSuiteController {

	private final CurrentIdentityProvider identity;

	private final EvalSuiteStorageService storage;

	private final EvalSuiteService service;

	private final EvalSuggestionService evalSuggestionService;

	private final EvalFunctionSuggestionService evalFunctionSuggestionService;

	/**
	 * @param identity 当前身份
	 * @param storage 套件目录及历史
	 * @param service 套件校验及执行
	 * @param evalSuggestionService 生成待审核建议
	 * @param evalFunctionSuggestionService 生成受限的自定义函数定义
	 */
	public EvalSuiteController(CurrentIdentityProvider identity, EvalSuiteStorageService storage,
			EvalSuiteService service, EvalSuggestionService evalSuggestionService,
			EvalFunctionSuggestionService evalFunctionSuggestionService) {
		this.evalFunctionSuggestionService = evalFunctionSuggestionService;
		this.identity = identity;
		this.storage = storage;
		this.service = service;
		this.evalSuggestionService = evalSuggestionService;
	}

	/**
	 * @param body 本次允许外发的判分说明及函数签名
	 * @return 可编辑的 Logic 定义，保存、测试与发布走现有函数入口
	 */
	@PostMapping("/suggest-function")
	@Operation(operationId = "aipEvalSuiteSuggestFunction", summary = "使用模型生成自定义评估函数草稿")
	@RequiresPermission(value = "aip:agent:read", label = "查看助手")
	@PermissionDependencies({ "system:llm-provider:execute", "logic:function:read", "logic:function:create" })
	public DataResponse<LogicDefinitionVO> suggestFunction(@Valid @RequestBody EvalFunctionRequestVO body) {
		LogicDefinitionDTO logicDefinition = this.evalFunctionSuggestionService.suggest(
				this.identity.getCurrentIdentity(), body.model().toDTO(), body.instructions(), body.inputType(),
				body.outputType(), body.confirmed());
		LogicDefinitionVO response = LogicDefinitionVO.from(logicDefinition);
		return DataResponse.success(response);
	}

	private static DataResponse<EvalSuiteVO> response(EvalSuiteDTO item) {
		return DataResponse.success(new EvalSuiteVO(item.id(), item.version(), item.definition(), item.audit()));
	}

	/**
	 * @param body 选定列名和已确认的外发说明
	 * @return 可编辑且尚未保存的建议
	 */
	@PostMapping("/suggest")
	@Operation(operationId = "aipEvalSuiteSuggest", summary = "使用模型生成评估用例和评估器草稿")
	@RequiresPermission(value = "aip:agent:read", label = "查看助手")
	@PermissionDependencies("system:llm-provider:execute")
	public DataResponse<EvalSuggestionsVO> suggest(@Valid @RequestBody EvalSuggestionRequestVO body) {
		var result = this.evalSuggestionService.suggest(this.identity.getCurrentIdentity(), body.model().toDTO(),
				body.columns(), body.expectedColumns(), body.instructions(), body.caseCount(), body.metricCount(),
				body.confirmed());
		return DataResponse.success(new EvalSuggestionsVO(result.cases(), result.metrics()));
	}

	/**
	 * @param keyword 名称关键字
	 * @param page 分页条件
	 * @return 分页查询套件结果
	 */
	@GetMapping("/list")
	@Operation(operationId = "aipEvalSuiteList", summary = "分页查询套件")
	@RequiresPermission(value = "aip:agent:read", label = "查看助手")
	public PageResponse<EvalSuiteSummaryVO> list(
			@Parameter(description = "名称关键字") @RequestParam(defaultValue = "") String keyword,
			@Valid @ModelAttribute PageRequest page) {
		var actor = this.identity.getCurrentIdentity();
		var rows = this.storage.list(actor, keyword, page.getPage(), page.getPageSize());
		return PageResponse.success(rows.items()
			.stream()
			.map(r -> new EvalSuiteSummaryVO(r.id(), r.name(), r.version(), r.targetCount(), r.caseCount(),
					r.metricCount(), r.updatedAt(), r.audit()))
			.toList(), rows.total(), page);
	}

	/**
	 * @param id 套件标识
	 * @return 查看评估套件结果
	 */
	@GetMapping("/{id}")
	@Operation(operationId = "aipEvalSuiteDetail", summary = "查看评估套件")
	@RequiresPermission(value = "aip:agent:read", label = "查看助手")
	public DataResponse<EvalSuiteVO> detail(@Parameter(description = "套件标识") @PathVariable String id) {
		var actor = this.identity.getCurrentIdentity();
		return response(this.storage.loadEvaluationSuite(actor, id));
	}

	/**
	 * @param body 已确认的套件操作
	 * @return 创建评估套件结果
	 */
	@PostMapping("/create")
	@Operation(operationId = "aipEvalSuiteCreate", summary = "创建评估套件")
	@RequiresPermission(value = "aip:agent:read", label = "查看助手")
	public DataResponse<EvalSuiteVO> create(@Valid @RequestBody EvalSuiteSaveVO body) {
		var actor = this.identity.getCurrentIdentity();
		return response(this.service.save(actor, null, body.version(), body.definition().toDTO()));
	}

	/**
	 * @param id 套件标识
	 * @param body 已确认的套件操作
	 * @return 更新评估套件结果
	 */
	@PostMapping("/{id}/update")
	@Operation(operationId = "aipEvalSuiteUpdate", summary = "更新评估套件")
	@RequiresPermission(value = "aip:agent:read", label = "查看助手")
	public DataResponse<EvalSuiteVO> update(@Parameter(description = "套件标识") @PathVariable String id,
			@Valid @RequestBody EvalSuiteSaveVO body) {
		var actor = this.identity.getCurrentIdentity();
		return response(this.service.save(actor, id, body.version(), body.definition().toDTO()));
	}

	/**
	 * @param id 套件标识
	 * @param body 已确认的套件操作
	 * @return 移除评估套件结果
	 */
	@PostMapping("/{id}/delete")
	@Operation(operationId = "aipEvalSuiteDelete", summary = "移除评估套件")
	@RequiresPermission(value = "aip:agent:read", label = "查看助手")
	public DataResponse<Boolean> delete(@Parameter(description = "套件标识") @PathVariable String id,
			@Valid @RequestBody EvalSuiteDeleteVO body) {
		var actor = this.identity.getCurrentIdentity();
		this.storage.delete(actor, id, body.version());
		return DataResponse.success(true);
	}

	/**
	 * @param id 套件标识
	 * @param body 已确认的套件操作
	 * @return 运行多目标联合评估结果
	 */
	@PostMapping("/{id}/run")
	@Operation(operationId = "aipEvalSuiteRun", summary = "运行多目标联合评估")
	@RequiresPermission(value = "aip:agent:read", label = "查看助手")
	public DataResponse<EvalSuiteExecutionVO> runEvaluationSuite(
			@Parameter(description = "套件标识") @PathVariable String id, @Valid @RequestBody EvalSuiteRunVO body) {
		var actor = this.identity.getCurrentIdentity();
		EvalSuiteRunDTO evalSuiteRun = this.service.runEvaluationSuite(actor, id, body.version(), body.confirmed(),
				body.graderConfirmed(), body.caseNumber(), body.iterations(), body.targets());
		EvalSuiteExecutionVO response = EvalSuiteExecutionVO.from(evalSuiteRun);
		return DataResponse.success(response);
	}

	/**
	 * @param id 套件标识
	 * @param page 分页条件
	 * @param runId 可选的特定运行标识
	 * @return 查询套件运行历史结果
	 */
	@GetMapping("/{id}/runs")
	@Operation(operationId = "aipEvalSuiteHistory", summary = "查询套件运行历史")
	@RequiresPermission(value = "aip:agent:read", label = "查看助手")
	public PageResponse<EvalSuiteExecutionVO> history(@Parameter(description = "套件标识") @PathVariable String id,
			@Parameter(description = "特定运行标识") @RequestParam(defaultValue = "") String runId,
			@Valid @ModelAttribute PageRequest page) {
		var actor = this.identity.getCurrentIdentity();
		var rows = this.storage.history(actor, id, page.getPage(), page.getPageSize(), runId);
		return PageResponse.success(rows.items().stream().map(EvalSuiteExecutionVO::from).toList(), rows.total(), page);
	}

}
