package io.ontoaxis.object.controller;

import jakarta.validation.Valid;

import io.ontoaxis.core.pagination.AccessPage;
import io.ontoaxis.core.pagination.PageRequest;
import io.ontoaxis.core.security.identity.CurrentIdentityProvider;
import io.ontoaxis.core.security.permission.PermissionDependencies;
import io.ontoaxis.core.security.permission.RequiresPermission;
import io.ontoaxis.object.dto.ObjectMappingPreviewDTO;
import io.ontoaxis.object.dto.ObjectTypeDetailDTO;
import io.ontoaxis.object.dto.ObjectTypeSummaryDTO;
import io.ontoaxis.object.enums.ObjectTypeStatus;
import io.ontoaxis.object.enums.ObjectTypeVisibility;
import io.ontoaxis.object.service.impl.ObjectTypeService;
import io.ontoaxis.object.vo.ObjectMappingPreviewVO;
import io.ontoaxis.object.vo.ObjectTypeChangeVO;
import io.ontoaxis.object.vo.ObjectTypeDetailVO;
import io.ontoaxis.object.vo.ObjectTypeSummaryVO;
import io.ontoaxis.object.vo.ObjectTypeWriteVO;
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
 * 按负责人维护对象类型，取数和保存同时校验上游功能权限。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@RestController
@RequestMapping("/api/object/type")
@Tag(name = "objectType", description = "对象类型和逻辑数据集映射")
public class ObjectTypeController {

	private final CurrentIdentityProvider currentIdentityProvider;

	private final ObjectTypeService objectTypeService;

	/** 使用可信会话中的操作人作为负责人。 */
	public ObjectTypeController(CurrentIdentityProvider currentIdentityProvider, ObjectTypeService objectTypeService) {
		this.currentIdentityProvider = currentIdentityProvider;
		this.objectTypeService = objectTypeService;
	}

	/** 仅搜索当前负责人可见的类型。 */
	@GetMapping("/list")
	@Operation(operationId = "objectTypeList", summary = "分页搜索对象类型")
	@RequiresPermission(value = "object:type:read", label = "查看对象类型")
	public PageResponse<ObjectTypeSummaryVO> list(
			@Parameter(description = "名称、API 名称或说明关键字") @RequestParam(defaultValue = "") String query,
			@Parameter(description = "对象类型状态") @RequestParam(required = false) ObjectTypeStatus status,
			@Parameter(description = "对象类型展示级别") @RequestParam(required = false) ObjectTypeVisibility visibility,
			@Valid @ModelAttribute PageRequest page) {
		AccessPage<ObjectTypeSummaryDTO> result = this.objectTypeService.list(
				this.currentIdentityProvider.getCurrentIdentity(), query, status, visibility, page.getPage(),
				page.getPageSize());
		return PageResponse.success(result.items().stream().map(ObjectTypeSummaryVO::from).toList(), result.total(),
				page);
	}

	/** 按需查看当前定义或历史版本。 */
	@GetMapping("/{id}/detail")
	@Operation(operationId = "objectTypeDetail", summary = "查看对象类型、映射、保存版本和引用")
	@RequiresPermission(value = "object:type:read", label = "查看对象类型")
	public DataResponse<ObjectTypeDetailVO> detail(@Parameter(description = "对象类型标识") @PathVariable String id,
			@Parameter(description = "保存版本，零表示当前版本") @RequestParam(defaultValue = "0") long release) {
		ObjectTypeDetailDTO objectTypeDetailResult = this.objectTypeService
			.detail(this.currentIdentityProvider.getCurrentIdentity(), id, release);
		ObjectTypeDetailVO response = ObjectTypeDetailVO.from(objectTypeDetailResult);
		return DataResponse.success(response);
	}

	/** 新建对象类型。 */
	@PostMapping("/create")
	@Operation(operationId = "objectTypeCreate", summary = "新建对象类型")
	@RequiresPermission(value = "object:type:create", label = "创建对象类型")
	@PermissionDependencies({ "object:type:execute", "dataset:definition:read", "dataset:definition:execute",
			"pipeline:flow:read", "dataconnection:data-source:read", "dataconnection:data-source:execute" })
	public DataResponse<ObjectTypeDetailVO> create(@Valid @RequestBody ObjectTypeWriteVO body) {
		ObjectTypeDetailDTO objectTypeDetail = this.objectTypeService
			.create(this.currentIdentityProvider.getCurrentIdentity(), body.version(), body.definition().toDTO());
		ObjectTypeDetailVO response = ObjectTypeDetailVO.from(objectTypeDetail);
		return DataResponse.success(response);
	}

	/** 修改对象类型。 */
	@PostMapping("/{id}/update")
	@Operation(operationId = "objectTypeUpdate", summary = "修改对象类型")
	@RequiresPermission(value = "object:type:update", label = "修改对象类型")
	@PermissionDependencies({ "object:type:execute", "dataset:definition:read", "dataset:definition:execute",
			"pipeline:flow:read", "dataconnection:data-source:read", "dataconnection:data-source:execute" })
	public DataResponse<ObjectTypeDetailVO> update(@Parameter(description = "对象类型标识") @PathVariable String id,
			@Valid @RequestBody ObjectTypeWriteVO body) {
		ObjectTypeDetailDTO objectTypeDetail = this.objectTypeService
			.update(this.currentIdentityProvider.getCurrentIdentity(), id, body.version(), body.definition().toDTO());
		ObjectTypeDetailVO response = ObjectTypeDetailVO.from(objectTypeDetail);
		return DataResponse.success(response);
	}

	/** 试跑对象映射与质量检查。 */
	@PostMapping("/preview")
	@Operation(operationId = "objectTypePreview", summary = "试跑对象映射与质量检查")
	@RequiresPermission(value = "object:type:execute", label = "预览对象映射")
	@PermissionDependencies({ "dataset:definition:read", "dataset:definition:execute", "pipeline:flow:read",
			"dataconnection:data-source:read", "dataconnection:data-source:execute" })
	public DataResponse<ObjectMappingPreviewVO> preview(@Valid @RequestBody ObjectTypeWriteVO body) {
		ObjectMappingPreviewDTO objectMappingPreview = this.objectTypeService
			.preview(this.currentIdentityProvider.getCurrentIdentity(), body.definition().toDTO());
		ObjectMappingPreviewVO response = ObjectMappingPreviewVO.from(objectMappingPreview);
		return DataResponse.success(response);
	}

	/** 仅移除无活动引用的对象类型，类型标识不会复用。 */
	@PostMapping("/{id}/delete")
	@Operation(operationId = "objectTypeDelete", summary = "删除对象类型")
	@RequiresPermission(value = "object:type:delete", label = "删除对象类型")
	public BaseResponse delete(@Parameter(description = "对象类型标识") @PathVariable String id,
			@Valid @RequestBody ObjectTypeChangeVO body) {
		this.objectTypeService.delete(this.currentIdentityProvider.getCurrentIdentity(), id, body.version());
		return BaseResponse.success();
	}

}
