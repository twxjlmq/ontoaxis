package io.ontoaxis.object.controller;

import jakarta.validation.Valid;

import io.ontoaxis.core.pagination.PageRequest;
import io.ontoaxis.core.security.identity.CurrentIdentityProvider;
import io.ontoaxis.core.security.permission.PermissionDependencies;
import io.ontoaxis.core.security.permission.RequiresPermission;
import io.ontoaxis.object.dto.SavedObjectSetDTO;
import io.ontoaxis.object.service.impl.SavedObjectSetService;
import io.ontoaxis.object.vo.ObjectSetSummaryVO;
import io.ontoaxis.object.vo.ObjectTypeChangeVO;
import io.ontoaxis.object.vo.SavedObjectSetVO;
import io.ontoaxis.object.vo.SaveObjectSetVO;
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
 * 对象浏览器的个人集合与版本历史。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@RestController
@RequestMapping("/api/object/set")
@Tag(name = "objectSet", description = "已保存对象集合")
public class SavedObjectSetController {

	private final CurrentIdentityProvider currentIdentityProvider;

	private final SavedObjectSetService savedObjectSetService;

	/**
	 * @param currentIdentityProvider 当前身份
	 * @param savedObjectSetService 对象集合服务
	 */
	public SavedObjectSetController(CurrentIdentityProvider currentIdentityProvider,
			SavedObjectSetService savedObjectSetService) {
		this.currentIdentityProvider = currentIdentityProvider;
		this.savedObjectSetService = savedObjectSetService;
	}

	/**
	 * @param typeId 对象类型
	 * @param q 名称或说明检索
	 * @param page 分页
	 * @return 个人集合
	 */
	@GetMapping("/list")
	@Operation(operationId = "objectSetList", summary = "查询已保存对象集合")
	@RequiresPermission(value = "object:set:read", label = "查看对象集合")
	@PermissionDependencies({ "object:type:read", "object:instance:read" })
	public PageResponse<ObjectSetSummaryVO> list(@Parameter(description = "对象类型标识") @RequestParam String typeId,
			@Parameter(description = "名称或说明检索") @RequestParam(defaultValue = "") String q,
			@Valid @ModelAttribute PageRequest page) {
		var rows = this.savedObjectSetService.list(this.currentIdentityProvider.getCurrentIdentity(), typeId, q,
				page.getPage(), page.getPageSize());
		return PageResponse.success(rows.items().stream().map(ObjectSetSummaryVO::from).toList(), rows.total(), page);
	}

	/**
	 * @param id 集合标识
	 * @param version 固定版本
	 * @return 当前可用的查询条件
	 */
	@GetMapping("/{id}/detail")
	@Operation(operationId = "objectSetDetail", summary = "读取集合条件或固定清单")
	@RequiresPermission(value = "object:set:read", label = "查看对象集合")
	@PermissionDependencies({ "object:type:read", "object:instance:read" })
	public DataResponse<SavedObjectSetVO> detail(@Parameter(description = "集合标识") @PathVariable String id,
			@Parameter(description = "版本，零表示最新版") @RequestParam(defaultValue = "0") long version) {
		SavedObjectSetDTO savedObjectSet = this.savedObjectSetService
			.detail(this.currentIdentityProvider.getCurrentIdentity(), id, version);
		SavedObjectSetVO response = SavedObjectSetVO.from(savedObjectSet);
		return DataResponse.success(response);
	}

	/**
	 * @param id 集合标识
	 * @param page 分页
	 * @return 集合历史摘要
	 */
	@GetMapping("/{id}/history")
	@Operation(operationId = "objectSetHistory", summary = "查询集合版本历史")
	@RequiresPermission(value = "object:set:read", label = "查看对象集合")
	@PermissionDependencies({ "object:type:read", "object:instance:read" })
	public PageResponse<ObjectSetSummaryVO> history(@Parameter(description = "集合标识") @PathVariable String id,
			@Valid @ModelAttribute PageRequest page) {
		var rows = this.savedObjectSetService.history(this.currentIdentityProvider.getCurrentIdentity(), id,
				page.getPage(), page.getPageSize());
		return PageResponse.success(rows.items().stream().map(ObjectSetSummaryVO::from).toList(), rows.total(), page);
	}

	/**
	 * @param body 集合定义
	 * @return 第一版
	 */
	@PostMapping("/create")
	@Operation(operationId = "objectSetCreate", summary = "新建对象集合")
	@RequiresPermission(value = "object:set:create", label = "新建对象集合")
	@PermissionDependencies({ "object:set:read", "object:type:read", "object:instance:read" })
	public DataResponse<SavedObjectSetVO> create(@Valid @RequestBody SaveObjectSetVO body) {
		SavedObjectSetDTO savedObjectSet = this.savedObjectSetService
			.save(this.currentIdentityProvider.getCurrentIdentity(), body.toDTO(""));
		SavedObjectSetVO response = SavedObjectSetVO.from(savedObjectSet);
		return DataResponse.success(response);
	}

	/**
	 * @param id 集合标识
	 * @param body 集合定义和预期版本
	 * @return 新版本
	 */
	@PostMapping("/{id}/update")
	@Operation(operationId = "objectSetUpdate", summary = "编辑对象集合")
	@RequiresPermission(value = "object:set:update", label = "编辑对象集合")
	@PermissionDependencies({ "object:set:read", "object:type:read", "object:instance:read" })
	public DataResponse<SavedObjectSetVO> update(@Parameter(description = "集合标识") @PathVariable String id,
			@Valid @RequestBody SaveObjectSetVO body) {
		SavedObjectSetDTO savedObjectSet = this.savedObjectSetService
			.save(this.currentIdentityProvider.getCurrentIdentity(), body.toDTO(id));
		SavedObjectSetVO response = SavedObjectSetVO.from(savedObjectSet);
		return DataResponse.success(response);
	}

	/**
	 * @param id 集合标识
	 * @param body 预期版本
	 * @return 移除结果
	 */
	@PostMapping("/{id}/delete")
	@Operation(operationId = "objectSetDelete", summary = "删除对象集合")
	@RequiresPermission(value = "object:set:delete", label = "删除对象集合")
	@PermissionDependencies({ "object:set:read", "object:type:read", "object:instance:read" })
	public BaseResponse delete(@Parameter(description = "集合标识") @PathVariable String id,
			@Valid @RequestBody ObjectTypeChangeVO body) {
		this.savedObjectSetService.delete(this.currentIdentityProvider.getCurrentIdentity(), id, body.version());
		return BaseResponse.success();
	}

}
