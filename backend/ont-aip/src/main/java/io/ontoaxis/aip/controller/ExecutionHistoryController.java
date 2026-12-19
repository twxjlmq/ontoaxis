package io.ontoaxis.aip.controller;

import io.ontoaxis.aip.dto.ExecutionFilterDTO;
import io.ontoaxis.aip.dto.ExecutionLogsDTO;
import io.ontoaxis.aip.dto.ExecutionPageDTO;
import io.ontoaxis.aip.dto.ExecutionTraceDTO;
import io.ontoaxis.aip.service.impl.ExecutionHistoryService;
import io.ontoaxis.aip.vo.ExecutionPageVO;
import io.ontoaxis.aip.vo.ExecutionLogsVO;
import io.ontoaxis.aip.vo.ExecutionTraceVO;
import io.ontoaxis.core.pagination.PageRequest;
import io.ontoaxis.core.security.authorization.AuthorizationService;
import io.ontoaxis.core.security.permission.RequiresPermission;
import io.ontoaxis.web.web.DataResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 跨模块追踪及原始执行记录反查。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@RestController
@RequestMapping("/api/aip/observability")
@Tag(name = "AIP Observability")
public class ExecutionHistoryController {

	private final AuthorizationService authorizationService;

	private final ExecutionHistoryService executionHistoryService;

	/**
	 * @param authorizationService 当前授权
	 * @param executionHistoryService 链路查询
	 */
	public ExecutionHistoryController(AuthorizationService authorizationService,
			ExecutionHistoryService executionHistoryService) {
		this.authorizationService = authorizationService;
		this.executionHistoryService = executionHistoryService;
	}

	/**
	 * @param kind 执行类型
	 * @param status 调用段状态
	 * @param keyword 关键词
	 * @param days 最近天数
	 * @param page 分页
	 * @return 按调用链分组的历史
	 */
	@GetMapping("/traces")
	@Operation(operationId = "aipExecutionChains", summary = "查询跨模块调用链")
	@RequiresPermission(value = "aip:observability:read", label = "查看 AIP 可观测性")
	public DataResponse<ExecutionPageVO> list(
			@Parameter(description = "调用类型") @RequestParam(defaultValue = "") String kind,
			@Parameter(description = "调用状态") @RequestParam(defaultValue = "") String status,
			@Parameter(description = "资源、请求、链路标识或错误码") @RequestParam(defaultValue = "") String keyword,
			@Parameter(description = "最近天数，1至30") @RequestParam(defaultValue = "7") int days,
			@Valid @ModelAttribute PageRequest page) {
		ExecutionPageDTO executionPage = executionHistoryService.list(authorizationService.currentAuthorization(),
				new ExecutionFilterDTO(kind, keyword, status, days, page.getPage(), page.getPageSize()));
		ExecutionPageVO response = ExecutionPageVO.from(executionPage);
		return DataResponse.success(response);
	}

	/**
	 * @param traceId 调用链标识
	 * @return 可见执行段
	 */
	@GetMapping("/traces/{traceId}")
	@Operation(operationId = "aipExecutionTrace", summary = "查看调用链时间线")
	@RequiresPermission(value = "aip:observability:read", label = "查看 AIP 可观测性")
	public DataResponse<ExecutionTraceVO> trace(@Parameter(description = "调用链标识") @PathVariable String traceId) {
		ExecutionTraceDTO executionTrace = executionHistoryService.trace(authorizationService.currentAuthorization(),
				traceId);
		ExecutionTraceVO response = ExecutionTraceVO.from(executionTrace);
		return DataResponse.success(response);
	}

	/**
	 * @param kind 原始执行类型
	 * @param resourceId 资源标识
	 * @param requestId 执行请求
	 * @return 原始记录对应的链路
	 */
	@GetMapping("/traces/lookup")
	@Operation(operationId = "aipLookupExecutionTrace", summary = "从原始运行定位调用链")
	@RequiresPermission(value = "aip:observability:read", label = "查看 AIP 可观测性")
	public DataResponse<ExecutionTraceVO> lookup(@Parameter(description = "AGENT 或 AI_LOGIC") @RequestParam String kind,
			@Parameter(description = "资源标识") @RequestParam String resourceId,
			@Parameter(description = "请求标识") @RequestParam String requestId) {
		ExecutionTraceDTO executionTrace = executionHistoryService.lookup(authorizationService.currentAuthorization(),
				kind, resourceId, requestId);
		ExecutionTraceVO response = ExecutionTraceVO.from(executionTrace);
		return DataResponse.success(response);
	}

	/**
	 * @param kind 调用类型
	 * @param keyword 错误码、资源、请求或链路
	 * @param days 回溯天数
	 * @param level 日志级别
	 * @param page 分页
	 * @return 当前可见的执行日志
	 */
	@GetMapping("/logs")
	@Operation(operationId = "aipExecutionLogs", summary = "查询执行事件、错误聚合和模型用量")
	@RequiresPermission(value = "aip:observability:read", label = "查看 AIP 可观测性")
	public DataResponse<ExecutionLogsVO> logs(
			@Parameter(description = "服务类型") @RequestParam(defaultValue = "") String kind,
			@Parameter(description = "关键字") @RequestParam(defaultValue = "") String keyword,
			@Parameter(description = "最近天数") @RequestParam(defaultValue = "7") int days,
			@Parameter(description = "明细等级 INFO 或 ERROR") @RequestParam(defaultValue = "") String level,
			@Valid @ModelAttribute PageRequest page) {
		var filter = new ExecutionFilterDTO(kind, keyword, "", days, page.getPage(), page.getPageSize());
		ExecutionLogsDTO executionLogs = executionHistoryService.logs(authorizationService.currentAuthorization(),
				filter, level);
		ExecutionLogsVO response = ExecutionLogsVO.from(executionLogs);
		return DataResponse.success(response);
	}

}
