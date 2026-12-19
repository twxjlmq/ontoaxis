package io.ontoaxis.automation.controller;

import jakarta.validation.Valid;

import io.ontoaxis.automation.dto.AutomationDetailDTO;
import io.ontoaxis.automation.dto.AutomationSummaryDTO;
import io.ontoaxis.automation.enums.AutomationStatus;
import io.ontoaxis.automation.service.impl.AutomationCatalogService;
import io.ontoaxis.automation.vo.AutomationDetailVO;
import io.ontoaxis.automation.vo.AutomationSummaryVO;
import io.ontoaxis.automation.vo.AutomationVersionVO;
import io.ontoaxis.automation.vo.AutomationWriteVO;
import io.ontoaxis.core.pagination.AccessPage;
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
 * 自动化规则目录、工作定义与发布。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@RestController
@RequestMapping("/api/automation/rule")
@Tag(name = "AutomationRule", description = "自动化规则管理")
public class AutomationRuleController {

	private final CurrentIdentityProvider currentIdentityProvider;

	private final AutomationCatalogService automationCatalogService;

	/**
	 * @param currentIdentityProvider 当前可信身份
	 * @param automationCatalogService 规则目录
	 */
	public AutomationRuleController(CurrentIdentityProvider currentIdentityProvider,
			AutomationCatalogService automationCatalogService) {
		this.currentIdentityProvider = currentIdentityProvider;
		this.automationCatalogService = automationCatalogService;
	}

	/**
	 * @param query 搜索关键字
	 * @param status 状态，空值表示不限
	 * @param page 分页请求
	 * @return 当前用户的自动化规则摘要
	 */
	@GetMapping("/list")
	@Operation(operationId = "automationRuleList", summary = "分页搜索自动化规则")
	@RequiresPermission(value = "automation:rule:read", label = "查看自动化")
	public PageResponse<AutomationSummaryVO> list(
			@Parameter(description = "名称或说明关键字") @RequestParam(defaultValue = "") String query,
			@Parameter(description = "按状态筛选，空值不限") @RequestParam(required = false) AutomationStatus status,
			@Valid @ModelAttribute PageRequest page) {
		AccessPage<AutomationSummaryDTO> result = this.automationCatalogService
			.list(this.currentIdentityProvider.getCurrentIdentity(), query, status, page.getPage(), page.getPageSize());
		return PageResponse.success(result.items().stream().map(AutomationSummaryVO::from).toList(), result.total(),
				page);
	}

	/**
	 * @param id 规则标识
	 * @param release 目标发布序号，零为当前工作定义
	 * @return 自动化规则详情
	 */
	@GetMapping("/{id}/detail")
	@Operation(operationId = "automationRuleDetail", summary = "查看自动化工作定义或发布快照")
	@RequiresPermission(value = "automation:rule:read", label = "查看自动化")
	public DataResponse<AutomationDetailVO> detail(@Parameter(description = "规则标识") @PathVariable String id,
			@Parameter(description = "发布序号，零为当前工作定义") @RequestParam(defaultValue = "0") long release) {
		AutomationDetailDTO automationDetail = this.automationCatalogService
			.detail(this.currentIdentityProvider.getCurrentIdentity(), id, release);
		AutomationDetailVO response = AutomationDetailVO.from(automationDetail);
		return DataResponse.success(response);
	}

	/**
	 * @param body 工作版本及定义
	 * @return 最新自动化规则详情
	 */
	@PostMapping("/create")
	@Operation(operationId = "automationRuleCreate", summary = "创建自动化草稿")
	@RequiresPermission(value = "automation:rule:create", label = "创建自动化")
	@PermissionDependencies({ "automation:rule:read" })
	public DataResponse<AutomationDetailVO> create(@Valid @RequestBody AutomationWriteVO body) {
		AutomationDetailDTO automationDetail = this.automationCatalogService
			.save(this.currentIdentityProvider.getCurrentIdentity(), null, body.version(), body.definition().toDTO());
		AutomationDetailVO response = AutomationDetailVO.from(automationDetail);
		return DataResponse.success(response);
	}

	/**
	 * @param id 规则标识
	 * @param body 工作版本及定义
	 * @return 最新自动化规则详情
	 */
	@PostMapping("/{id}/update")
	@Operation(operationId = "automationRuleUpdate", summary = "修改自动化草稿")
	@RequiresPermission(value = "automation:rule:update", label = "修改自动化")
	@PermissionDependencies({ "automation:rule:read" })
	public DataResponse<AutomationDetailVO> update(@Parameter(description = "规则标识") @PathVariable String id,
			@Valid @RequestBody AutomationWriteVO body) {
		AutomationDetailDTO automationDetail = this.automationCatalogService
			.save(this.currentIdentityProvider.getCurrentIdentity(), id, body.version(), body.definition().toDTO());
		AutomationDetailVO response = AutomationDetailVO.from(automationDetail);
		return DataResponse.success(response);
	}

	/**
	 * @param id 规则标识
	 * @param body 当前工作版本
	 * @return 最新自动化规则详情
	 */
	@PostMapping("/{id}/publish")
	@Operation(operationId = "automationRulePublish", summary = "发布并启用自动化规则")
	@RequiresPermission(value = "automation:rule:publish", label = "发布自动化")
	@PermissionDependencies({ "automation:rule:read", "automation:rule:execute" })
	public DataResponse<AutomationDetailVO> publish(@Parameter(description = "规则标识") @PathVariable String id,
			@Valid @RequestBody AutomationVersionVO body) {
		AutomationDetailDTO automationDetail = this.automationCatalogService
			.publish(this.currentIdentityProvider.getCurrentIdentity(), id, body.version());
		AutomationDetailVO response = AutomationDetailVO.from(automationDetail);
		return DataResponse.success(response);
	}

	/**
	 * @param id 规则标识
	 * @param body 当前工作版本
	 * @return 最新自动化规则详情
	 */
	@PostMapping("/{id}/disable")
	@Operation(operationId = "automationRuleDisable", summary = "停止接收新事件，已启动的运行继续按原版本执行")
	@RequiresPermission(value = "automation:rule:publish", label = "发布自动化")
	@PermissionDependencies({ "automation:rule:read" })
	public DataResponse<AutomationDetailVO> disable(@Parameter(description = "规则标识") @PathVariable String id,
			@Valid @RequestBody AutomationVersionVO body) {
		AutomationDetailDTO automationDetail = this.automationCatalogService
			.disable(this.currentIdentityProvider.getCurrentIdentity(), id, body.version());
		AutomationDetailVO response = AutomationDetailVO.from(automationDetail);
		return DataResponse.success(response);
	}

	/**
	 * @param id 规则标识
	 * @param body 当前工作版本
	 * @return 删除结果
	 */
	@PostMapping("/{id}/delete")
	@Operation(operationId = "automationRuleDelete", summary = "删除未发布的自动化草稿")
	@RequiresPermission(value = "automation:rule:delete", label = "删除自动化")
	@PermissionDependencies({ "automation:rule:read" })
	public BaseResponse delete(@Parameter(description = "规则标识") @PathVariable String id,
			@Valid @RequestBody AutomationVersionVO body) {
		this.automationCatalogService.delete(this.currentIdentityProvider.getCurrentIdentity(), id, body.version());
		return BaseResponse.success();
	}

}
