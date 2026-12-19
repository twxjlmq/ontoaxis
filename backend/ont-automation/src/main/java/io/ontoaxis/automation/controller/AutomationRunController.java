package io.ontoaxis.automation.controller;

import io.ontoaxis.automation.dto.AutomationPreviewDTO;
import io.ontoaxis.automation.dto.AutomationRunDTO;
import io.ontoaxis.automation.service.impl.AutomationRunService;
import io.ontoaxis.automation.vo.AutomationRunVO;
import io.ontoaxis.automation.vo.AutomationPreviewVO;
import io.ontoaxis.automation.vo.AutomationVersionVO;
import io.ontoaxis.core.pagination.PageRequest;
import io.ontoaxis.core.security.identity.CurrentIdentityProvider;
import io.ontoaxis.core.security.permission.PermissionDependencies;
import io.ontoaxis.core.security.permission.RequiresPermission;
import io.ontoaxis.web.web.DataResponse;
import io.ontoaxis.web.web.PageResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/**
 * 规则预检、执行历史和死信重试。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@RestController
@RequestMapping("/api/automation/rule")
@Tag(name = "AutomationRun", description = "自动化测试与运行")
public class AutomationRunController {

	private final CurrentIdentityProvider currentIdentityProvider;

	private final AutomationRunService automationRunService;

	/**
	 * @param currentIdentityProvider 当前可信身份
	 * @param automationRunService 执行管理
	 */
	public AutomationRunController(CurrentIdentityProvider currentIdentityProvider,
			AutomationRunService automationRunService) {
		this.currentIdentityProvider = currentIdentityProvider;
		this.automationRunService = automationRunService;
	}

	/**
	 * @param id 规则标识
	 * @param body 草稿版本
	 * @return 最近事件只读预检
	 */
	@PostMapping("/{id}/preview")
	@Operation(operationId = "automationRunPreview", summary = "测试规则条件和效果")
	@RequiresPermission(value = "automation:rule:execute", label = "执行自动化")
	@PermissionDependencies("automation:rule:read")
	public DataResponse<AutomationPreviewVO> preview(@Parameter(description = "规则标识") @PathVariable String id,
			@Valid @RequestBody AutomationVersionVO body) {
		AutomationPreviewDTO automationPreview = this.automationRunService
			.preview(this.currentIdentityProvider.getCurrentIdentity(), id, body.version());
		AutomationPreviewVO response = AutomationPreviewVO.from(automationPreview);
		return DataResponse.success(response);
	}

	/**
	 * @param id 规则标识
	 * @param status 空串或 DEAD
	 * @param page 分页条件
	 * @return 运行历史
	 */
	@GetMapping("/{id}/runs")
	@Operation(operationId = "automationRunList", summary = "查询自动化运行历史")
	@RequiresPermission(value = "automation:rule:read", label = "查看自动化")
	public PageResponse<AutomationRunVO> list(@Parameter(description = "规则标识") @PathVariable String id,
			@Parameter(description = "留空查询全部，DEAD 仅查死信") @RequestParam(defaultValue = "") String status,
			@Valid @ModelAttribute PageRequest page) {
		var result = this.automationRunService.list(this.currentIdentityProvider.getCurrentIdentity(), id, status,
				page.getPage(), page.getPageSize());
		return PageResponse.success(result.items().stream().map(AutomationRunVO::from).toList(), result.total(), page);
	}

	/**
	 * @param id 规则标识
	 * @param runId 运行标识
	 * @return 重新入队后的记录
	 */
	@PostMapping("/{id}/runs/{runId}/retry")
	@Operation(operationId = "automationRunRetry", summary = "复核权限并重试死信")
	@RequiresPermission(value = "automation:rule:execute", label = "执行自动化")
	@PermissionDependencies("automation:rule:read")
	public DataResponse<AutomationRunVO> retry(@Parameter(description = "规则标识") @PathVariable String id,
			@Parameter(description = "运行标识") @PathVariable String runId) {
		AutomationRunDTO automationRun = this.automationRunService
			.retry(this.currentIdentityProvider.getCurrentIdentity(), id, runId);
		AutomationRunVO response = AutomationRunVO.from(automationRun);
		return DataResponse.success(response);
	}

}
