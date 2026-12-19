package io.ontoaxis.basic.controller;

import jakarta.validation.Valid;

import io.ontoaxis.core.security.context.AuthorizationMetadataContext;
import io.ontoaxis.core.security.permission.RequiresPermission;
import io.ontoaxis.core.pagination.AccessPage;
import io.ontoaxis.web.web.BaseResponse;
import io.ontoaxis.web.web.DataResponse;
import io.ontoaxis.web.web.ListResponse;
import io.ontoaxis.core.pagination.PageRequest;
import io.ontoaxis.web.web.PageResponse;
import io.ontoaxis.basic.capability.MenuPermissions;
import io.ontoaxis.basic.capability.OperationTypePermissions;
import io.ontoaxis.basic.dto.WriteMetadataDTO;
import io.ontoaxis.basic.dto.OperationTypeDTO;
import io.ontoaxis.basic.service.OperationTypeService;
import io.ontoaxis.basic.vo.OperationTypeVO;
import io.ontoaxis.basic.vo.SaveOperationTypeVO;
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
 * 适配操作类型管理及菜单候选查询，响应禁止缓存。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Tag(name = "operationType", description = "适配操作类型管理及菜单候选查询，响应禁止缓存。")
@RestController
@RequestMapping("/api/system/operation-type")
public class OperationTypeController {

	private final AuthorizationMetadataContext authorizationContext;

	private final OperationTypeService operationTypeService;

	/**
	 * 读取操作类型分页。
	 * @param operationTypeService 受权限保护的目录业务用例
	 * @param authorizationContext 已校验的服务端入口上下文
	 */
	public OperationTypeController(OperationTypeService operationTypeService,
			AuthorizationMetadataContext authorizationContext) {
		this.authorizationContext = authorizationContext;
		this.operationTypeService = operationTypeService;
	}

	/**
	 * 读取操作类型分页。
	 * @param query 搜索词
	 * @param pageRequest 统一分页
	 * @return 有界目录页
	 */
	@Operation(operationId = "operationTypeList", summary = "读取操作类型分页。")
	@GetMapping("/list")
	@RequiresPermission(value = OperationTypePermissions.READ_PERMISSION, label = "查看操作类型")
	public PageResponse<OperationTypeVO> list(
			@Parameter(description = "搜索关键词") @RequestParam(defaultValue = "") String query,
			@Valid @ModelAttribute PageRequest pageRequest) {
		AccessPage<OperationTypeDTO> page = this.operationTypeService.findTypes(query, pageRequest.getPage(),
				pageRequest.getPageSize());
		return PageResponse.success(page.items().stream().map(OperationTypeVO::fromDTO).toList(), page.total(),
				pageRequest);
	}

	/**
	 * 读取菜单编辑所需全部类型候选。
	 * @return 包括已停用项的候选，供保留旧引用
	 */
	@Operation(operationId = "operationTypeOptions", summary = "读取菜单编辑所需全部类型候选。")
	@GetMapping("/options")
	@RequiresPermission(value = MenuPermissions.READ_PERMISSION, label = "查看菜单")
	public ListResponse<OperationTypeVO> options() {
		return ListResponse.success(
				this.operationTypeService.findOperationTypeOptions().stream().map(OperationTypeVO::fromDTO).toList());
	}

	/**
	 * 新增操作类型。
	 * @param command 类型定义
	 * @return 新目录项
	 */
	@Operation(operationId = "operationTypeCreate", summary = "新增操作类型。")
	@PostMapping("/create")
	@RequiresPermission(value = OperationTypePermissions.CREATE_PERMISSION, label = "新增操作类型")
	public DataResponse<OperationTypeVO> create(@Valid @RequestBody SaveOperationTypeVO command) {
		WriteMetadataDTO metadata = WriteMetadataDTO.fromAuthorization(this.authorizationContext.requireCurrent());
		OperationTypeDTO operationType = this.operationTypeService.create(command.toDTO(), metadata);
		OperationTypeVO response = OperationTypeVO.fromDTO(operationType);
		return DataResponse.success(response);
	}

	/**
	 * 修改操作类型。
	 * @param id 类型ID
	 * @param command 完整定义
	 * @return 更新结果
	 */
	@Operation(operationId = "operationTypeUpdate", summary = "修改操作类型。")
	@PostMapping("/{id}/update")
	@RequiresPermission(value = OperationTypePermissions.UPDATE_PERMISSION, label = "修改操作类型")
	public DataResponse<OperationTypeVO> update(
			@Parameter(description = "目标资源稳定ID", required = true) @PathVariable String id,
			@Valid @RequestBody SaveOperationTypeVO command) {
		WriteMetadataDTO metadata = WriteMetadataDTO.fromAuthorization(this.authorizationContext.requireCurrent());
		OperationTypeDTO operationType = this.operationTypeService.update(id, command.toDTO(), metadata);
		OperationTypeVO response = OperationTypeVO.fromDTO(operationType);
		return DataResponse.success(response);
	}

	/**
	 * 删除无引用的非内置类型。
	 * @param id 类型ID
	 * @return 删除状态
	 */
	@Operation(operationId = "operationTypeDelete", summary = "删除无引用的非内置类型。")
	@PostMapping("/{id}/delete")
	@RequiresPermission(value = OperationTypePermissions.DELETE_PERMISSION, label = "删除操作类型")
	public BaseResponse delete(@Parameter(description = "目标资源稳定ID", required = true) @PathVariable String id) {
		WriteMetadataDTO metadata = WriteMetadataDTO.fromAuthorization(this.authorizationContext.requireCurrent());
		this.operationTypeService.delete(id, metadata);
		return BaseResponse.success();
	}

}
