package io.ontoaxis.aip.controller;

import jakarta.validation.Valid;

import io.ontoaxis.aip.dto.ObservationDTO;
import io.ontoaxis.aip.dto.ObservationQueryDTO;
import io.ontoaxis.aip.service.impl.ObservabilityService;
import io.ontoaxis.aip.vo.ObservationVO;
import io.ontoaxis.core.pagination.PageRequest;
import io.ontoaxis.core.security.authorization.AuthorizationService;
import io.ontoaxis.core.security.permission.RequiresPermission;
import io.ontoaxis.web.web.DataResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 查看当前主体有权访问的 AIP 执行历史与趋势。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@RestController
@RequestMapping("/api/aip/observability")
@Tag(name = "AIP Observability")
public class ObservabilityController {

	private final AuthorizationService authorizationService;

	private final ObservabilityService observabilityService;

	/**
	 * @param authorizationService 当前主体和资源的授权范围
	 * @param observabilityService 运行监控
	 */
	public ObservabilityController(ObservabilityService observabilityService,
			AuthorizationService authorizationService) {
		this.authorizationService = authorizationService;
		this.observabilityService = observabilityService;
	}

	/**
	 * @param keyword 名称、请求标识或错误码
	 * @param kind 执行类型
	 * @param resourceId 资源标识
	 * @param model 模型名称
	 * @param status 执行状态
	 * @param release 运行版本，零为试跑
	 * @param minMs 最小耗时
	 * @param maxMs 最大耗时
	 * @param days 最近天数
	 * @param includeResources 是否返回血缘图资源用量
	 * @param page 分页条件
	 * @return 授权执行摘要与趋势
	 */
	@GetMapping("/executions")
	@Operation(operationId = "aipObservedExecutions", summary = "查询 AIP 执行历史、耗时与模型用量")
	@RequiresPermission(value = "aip:observability:read", label = "查看 AIP 可观测性")
	public DataResponse<ObservationVO> executions(
			@Parameter(description = "资源名称、请求标识或错误码") @RequestParam(defaultValue = "") String keyword,
			@Parameter(description = "AGENT 或 AI_LOGIC") @RequestParam(defaultValue = "") String kind,
			@Parameter(description = "指定资源标识") @RequestParam(defaultValue = "") String resourceId,
			@Parameter(description = "精确模型名称") @RequestParam(defaultValue = "") String model,
			@Parameter(description = "状态") @RequestParam(defaultValue = "") String status,
			@Parameter(description = "指定发布版本，零为试跑") @RequestParam(required = false) Long release,
			@Parameter(description = "最小耗时毫秒") @RequestParam(required = false) Long minMs,
			@Parameter(description = "最大耗时毫秒") @RequestParam(required = false) Long maxMs,
			@Parameter(description = "最近天数，1 至 30") @RequestParam(defaultValue = "7") int days,
			@Parameter(description = "包含工作流资源用量") @RequestParam(defaultValue = "false") boolean includeResources,
			@Valid @ModelAttribute PageRequest page) {
		ObservationDTO observation = this.observabilityService.executions(
				this.authorizationService.currentAuthorization(),
				new ObservationQueryDTO(keyword, kind, resourceId, model, status, days, page.getPage(),
						page.getPageSize(), includeResources, release, minMs, maxMs));
		ObservationVO response = ObservationVO.from(observation);
		return DataResponse.success(response);
	}

}
