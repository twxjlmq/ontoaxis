package io.ontoaxis.logic.controller;

import io.ontoaxis.core.pagination.AccessPage;
import io.ontoaxis.core.pagination.PageRequest;
import io.ontoaxis.core.security.identity.CurrentIdentityProvider;
import io.ontoaxis.core.security.permission.PermissionDependencies;
import io.ontoaxis.core.security.permission.RequiresPermission;
import io.ontoaxis.logic.dto.LogicDetailDTO;
import io.ontoaxis.logic.dto.LogicSummaryDTO;
import io.ontoaxis.logic.service.impl.LogicCatalogService;
import io.ontoaxis.logic.vo.LogicDetailVO;
import io.ontoaxis.logic.vo.LogicSummaryVO;
import io.ontoaxis.logic.vo.LogicVersionVO;
import io.ontoaxis.logic.vo.LogicWriteVO;
import io.ontoaxis.web.web.BaseResponse;
import io.ontoaxis.web.web.DataResponse;
import io.ontoaxis.web.web.PageResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Logic 函数目录、工作定义及发布版本管理。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@RestController
@RequestMapping("/api/logic/function")
@Tag(name = "LogicFunction", description = "Logic 函数管理")
public class LogicFunctionController {

	private final CurrentIdentityProvider currentIdentityProvider;

	private final LogicCatalogService logicCatalogService;

	/**
	 * @param currentIdentityProvider 可信当前身份
	 * @param logicCatalogService 函数目录服务
	 */
	public LogicFunctionController(CurrentIdentityProvider currentIdentityProvider,
			LogicCatalogService logicCatalogService) {
		this.currentIdentityProvider = currentIdentityProvider;
		this.logicCatalogService = logicCatalogService;
	}

	/**
	 * @param query 名称、API 名称或说明关键字
	 * @param page 分页参数
	 * @return 函数摘要列表
	 */
	@GetMapping("/list")
	@Operation(operationId = "logicFunctionList", summary = "分页搜索函数")
	@RequiresPermission(value = "logic:function:read", label = "查看函数")
	public PageResponse<LogicSummaryVO> list(
			@Parameter(description = "名称、API 名称或说明关键字") @RequestParam(defaultValue = "") String query,
			@Valid @ModelAttribute PageRequest page) {
		AccessPage<LogicSummaryDTO> result = this.logicCatalogService
			.list(this.currentIdentityProvider.getCurrentIdentity(), query, page.getPage(), page.getPageSize());
		return PageResponse.success(result.items().stream().map(LogicSummaryVO::from).toList(), result.total(), page);
	}

	/**
	 * @param id 函数标识
	 * @param release 指定发布序号，零为当前工作定义
	 * @return 函数详情
	 */
	@GetMapping("/{id}/detail")
	@Operation(operationId = "logicFunctionDetail", summary = "查看当前函数或指定发布版本")
	@RequiresPermission(value = "logic:function:read", label = "查看函数")
	public DataResponse<LogicDetailVO> detail(@Parameter(description = "函数标识") @PathVariable String id,
			@Parameter(description = "指定发布序号，零为当前工作定义") @RequestParam(defaultValue = "0") long release) {
		LogicDetailDTO logicDetail = this.logicCatalogService.detail(this.currentIdentityProvider.getCurrentIdentity(),
				id, release);
		LogicDetailVO response = LogicDetailVO.from(logicDetail);
		return DataResponse.success(response);
	}

	/**
	 * 创建函数。
	 * @param body 版本及工作定义
	 * @return 保存后的函数详情
	 */
	@PostMapping("/create")
	@Operation(operationId = "logicFunctionCreate", summary = "创建函数")
	@RequiresPermission(value = "logic:function:create", label = "创建函数")
	@PermissionDependencies({ "logic:function:read" })
	public DataResponse<LogicDetailVO> create(@Valid @RequestBody LogicWriteVO body) {
		LogicDetailDTO logicDetail = this.logicCatalogService.save(this.currentIdentityProvider.getCurrentIdentity(),
				null, body.version(), body.definition().toDTO());
		LogicDetailVO response = LogicDetailVO.from(logicDetail);
		return DataResponse.success(response);
	}

	/**
	 * 修改函数。
	 * @param id 函数标识
	 * @param body 版本及工作定义
	 * @return 保存后的函数详情
	 */
	@PostMapping("/{id}/update")
	@Operation(operationId = "logicFunctionUpdate", summary = "修改函数")
	@RequiresPermission(value = "logic:function:update", label = "修改函数")
	@PermissionDependencies({ "logic:function:read" })
	public DataResponse<LogicDetailVO> update(@Parameter(description = "函数标识") @PathVariable String id,
			@Valid @RequestBody LogicWriteVO body) {
		LogicDetailDTO logicDetail = this.logicCatalogService.save(this.currentIdentityProvider.getCurrentIdentity(),
				id, body.version(), body.definition().toDTO());
		LogicDetailVO response = LogicDetailVO.from(logicDetail);
		return DataResponse.success(response);
	}

	/**
	 * 发布函数。
	 * @param id 函数标识
	 * @param body 当前版本
	 * @return 保存后的函数详情
	 */
	@PostMapping("/{id}/publish")
	@Operation(operationId = "logicFunctionPublish", summary = "发布函数")
	@RequiresPermission(value = "logic:function:publish", label = "发布函数")
	@PermissionDependencies({ "logic:function:read" })
	public DataResponse<LogicDetailVO> publish(@Parameter(description = "函数标识") @PathVariable String id,
			@Valid @RequestBody LogicVersionVO body) {
		LogicDetailDTO logicDetail = this.logicCatalogService.publish(this.currentIdentityProvider.getCurrentIdentity(),
				id, body.version());
		LogicDetailVO response = LogicDetailVO.from(logicDetail);
		return DataResponse.success(response);
	}

	/**
	 * 删除函数。
	 * @param id 函数标识
	 * @param body 当前版本
	 * @return 删除结果
	 */
	@PostMapping("/{id}/delete")
	@Operation(operationId = "logicFunctionDelete", summary = "删除函数")
	@RequiresPermission(value = "logic:function:delete", label = "删除函数")
	@PermissionDependencies({ "logic:function:read" })
	public BaseResponse delete(@Parameter(description = "函数标识") @PathVariable String id,
			@Valid @RequestBody LogicVersionVO body) {
		this.logicCatalogService.delete(this.currentIdentityProvider.getCurrentIdentity(), id, body.version());
		return BaseResponse.success();
	}

}
