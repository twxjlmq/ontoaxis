package io.ontoaxis.workshop.controller;

import jakarta.validation.Valid;

import io.ontoaxis.core.pagination.AccessPage;
import io.ontoaxis.core.pagination.PageRequest;
import io.ontoaxis.core.security.identity.CurrentIdentityProvider;
import io.ontoaxis.core.security.permission.PermissionDependencies;
import io.ontoaxis.core.security.permission.RequiresPermission;
import io.ontoaxis.web.web.BaseResponse;
import io.ontoaxis.web.web.DataResponse;
import io.ontoaxis.web.web.PageResponse;
import io.ontoaxis.workshop.dto.WorkshopDetailDTO;
import io.ontoaxis.workshop.dto.WorkshopSummaryDTO;
import io.ontoaxis.workshop.service.impl.WorkshopAppService;
import io.ontoaxis.workshop.vo.WorkshopDetailVO;
import io.ontoaxis.workshop.vo.WorkshopRollbackVO;
import io.ontoaxis.workshop.vo.WorkshopSummaryVO;
import io.ontoaxis.workshop.vo.WorkshopVersionVO;
import io.ontoaxis.workshop.vo.WorkshopWriteVO;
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
 * 业务应用的工作定义、发布快照和运行入口。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@RestController
@RequestMapping("/api/workshop/app")
@Tag(name = "WorkshopApp", description = "Workshop 业务应用")
public class WorkshopAppController {

	private final CurrentIdentityProvider currentIdentityProvider;

	private final WorkshopAppService workshopAppService;

	/**
	 * @param currentIdentityProvider 入口可信身份
	 * @param workshopAppService 业务应用工作定义和发布
	 */
	public WorkshopAppController(CurrentIdentityProvider currentIdentityProvider,
			WorkshopAppService workshopAppService) {
		this.currentIdentityProvider = currentIdentityProvider;
		this.workshopAppService = workshopAppService;
	}

	/**
	 * @param q 名称或说明关键字
	 * @param page 分页请求
	 * @return 本人的应用摘要和总数
	 */
	@GetMapping("/list")
	@Operation(operationId = "workshopAppList", summary = "分页搜索应用")
	@RequiresPermission(value = "workshop:app:read", label = "查看应用")
	public PageResponse<WorkshopSummaryVO> list(
			@Parameter(description = "名称或说明关键字") @RequestParam(defaultValue = "") String q,
			@Valid @ModelAttribute PageRequest page) {
		AccessPage<WorkshopSummaryDTO> result = this.workshopAppService
			.list(this.currentIdentityProvider.getCurrentIdentity(), q, page.getPage(), page.getPageSize());
		return PageResponse.success(result.items().stream().map(WorkshopSummaryVO::from).toList(), result.total(),
				page);
	}

	/**
	 * @param id 应用标识
	 * @param release 发布序号，零为工作定义
	 * @return 应用详情
	 */
	@GetMapping("/{id}/detail")
	@Operation(operationId = "workshopAppDetail", summary = "查看应用草稿或发布快照")
	@RequiresPermission(value = "workshop:app:read", label = "查看应用")
	public DataResponse<WorkshopDetailVO> detail(@Parameter(description = "应用标识") @PathVariable String id,
			@Parameter(description = "发布序号，零为工作定义") @RequestParam(defaultValue = "0") long release) {
		WorkshopDetailDTO workshopDetail = this.workshopAppService
			.detail(this.currentIdentityProvider.getCurrentIdentity(), id, release);
		WorkshopDetailVO response = WorkshopDetailVO.from(workshopDetail);
		return DataResponse.success(response);
	}

	/**
	 * @param id 应用标识
	 * @return 应用详情
	 */
	@GetMapping("/{id}/run")
	@Operation(operationId = "workshopAppRun", summary = "读取当前已发布的应用")
	@RequiresPermission(value = "workshop:app:run", label = "运行应用")
	public DataResponse<WorkshopDetailVO> loadPublishedApp(@Parameter(description = "应用标识") @PathVariable String id) {
		WorkshopDetailDTO workshopDetail = this.workshopAppService
			.loadPublishedApp(this.currentIdentityProvider.getCurrentIdentity(), id);
		WorkshopDetailVO response = WorkshopDetailVO.from(workshopDetail);
		return DataResponse.success(response);
	}

	/**
	 * @param body 工作版本和定义
	 * @return 应用详情
	 */
	@PostMapping("/create")
	@Operation(operationId = "workshopAppCreate", summary = "新建应用草稿")
	@RequiresPermission(value = "workshop:app:create", label = "新建应用")
	@PermissionDependencies({ "workshop:app:read" })
	public DataResponse<WorkshopDetailVO> create(@Valid @RequestBody WorkshopWriteVO body) {
		WorkshopDetailDTO workshopDetail = this.workshopAppService
			.create(this.currentIdentityProvider.getCurrentIdentity(), body.version(), body.definition().toDTO());
		WorkshopDetailVO response = WorkshopDetailVO.from(workshopDetail);
		return DataResponse.success(response);
	}

	/**
	 * @param id 应用标识
	 * @param body 工作版本和定义
	 * @return 应用详情
	 */
	@PostMapping("/{id}/update")
	@Operation(operationId = "workshopAppUpdate", summary = "保存应用草稿")
	@RequiresPermission(value = "workshop:app:update", label = "修改应用")
	@PermissionDependencies({ "workshop:app:read" })
	public DataResponse<WorkshopDetailVO> update(@Parameter(description = "应用标识") @PathVariable String id,
			@Valid @RequestBody WorkshopWriteVO body) {
		WorkshopDetailDTO workshopDetail = this.workshopAppService
			.update(this.currentIdentityProvider.getCurrentIdentity(), id, body.version(), body.definition().toDTO());
		WorkshopDetailVO response = WorkshopDetailVO.from(workshopDetail);
		return DataResponse.success(response);
	}

	/**
	 * @param id 应用标识
	 * @param body 当前工作版本
	 * @return 应用详情
	 */
	@PostMapping("/{id}/publish")
	@Operation(operationId = "workshopAppPublish", summary = "发布应用")
	@RequiresPermission(value = "workshop:app:publish", label = "发布应用")
	@PermissionDependencies({ "workshop:app:read" })
	public DataResponse<WorkshopDetailVO> publish(@Parameter(description = "应用标识") @PathVariable String id,
			@Valid @RequestBody WorkshopVersionVO body) {
		WorkshopDetailDTO workshopDetail = this.workshopAppService
			.publish(this.currentIdentityProvider.getCurrentIdentity(), id, body.version());
		WorkshopDetailVO response = WorkshopDetailVO.from(workshopDetail);
		return DataResponse.success(response);
	}

	/**
	 * @param id 应用标识
	 * @param body 当前工作版本
	 * @return 应用详情
	 */
	@PostMapping("/{id}/copy")
	@Operation(operationId = "workshopAppCopy", summary = "复制应用到独立草稿")
	@RequiresPermission(value = "workshop:app:create", label = "新建应用")
	@PermissionDependencies({ "workshop:app:read" })
	public DataResponse<WorkshopDetailVO> copy(@Parameter(description = "应用标识") @PathVariable String id,
			@Valid @RequestBody WorkshopVersionVO body) {
		WorkshopDetailDTO workshopDetail = this.workshopAppService
			.copy(this.currentIdentityProvider.getCurrentIdentity(), id, body.version());
		WorkshopDetailVO response = WorkshopDetailVO.from(workshopDetail);
		return DataResponse.success(response);
	}

	/**
	 * @param id 应用标识
	 * @param body 工作版本和回退目标
	 * @return 应用详情
	 */
	@PostMapping("/{id}/rollback")
	@Operation(operationId = "workshopAppRollback", summary = "从历史版本重新发布应用")
	@RequiresPermission(value = "workshop:app:publish", label = "发布应用")
	@PermissionDependencies({ "workshop:app:read" })
	public DataResponse<WorkshopDetailVO> rollback(@Parameter(description = "应用标识") @PathVariable String id,
			@Valid @RequestBody WorkshopRollbackVO body) {
		WorkshopDetailDTO workshopDetail = this.workshopAppService
			.rollback(this.currentIdentityProvider.getCurrentIdentity(), id, body.version(), body.release());
		WorkshopDetailVO response = WorkshopDetailVO.from(workshopDetail);
		return DataResponse.success(response);
	}

	/**
	 * @param id 应用标识
	 * @param body 当前工作版本
	 * @return 删除结果
	 */
	@PostMapping("/{id}/delete")
	@Operation(operationId = "workshopAppDelete", summary = "删除应用")
	@RequiresPermission(value = "workshop:app:delete", label = "删除应用")
	@PermissionDependencies({ "workshop:app:read" })
	public BaseResponse delete(@Parameter(description = "应用标识") @PathVariable String id,
			@Valid @RequestBody WorkshopVersionVO body) {
		this.workshopAppService.delete(this.currentIdentityProvider.getCurrentIdentity(), id, body.version());
		return BaseResponse.success();
	}

}
