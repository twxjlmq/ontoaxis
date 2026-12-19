package io.ontoaxis.object.controller;

import io.ontoaxis.core.pagination.PageRequest;
import io.ontoaxis.core.security.identity.CurrentIdentityProvider;
import io.ontoaxis.core.security.permission.PermissionDependencies;
import io.ontoaxis.core.security.permission.RequiresPermission;
import io.ontoaxis.object.dto.ActionTypeDTO;
import io.ontoaxis.object.service.impl.ActionTypeService;
import io.ontoaxis.object.vo.ActionTypeVO;
import io.ontoaxis.object.vo.ActionTypeWriteVO;
import io.ontoaxis.object.vo.ObjectTypeChangeVO;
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
 * 动作类型管理。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@RestController
@RequestMapping("/api/object/action")
@Tag(name = "ActionType", description = "动作类型管理")
public class ActionTypeController {

	private final CurrentIdentityProvider currentIdentityProvider;

	private final ActionTypeService actionTypeService;

	/**
	 * 使用当前可信身份访问动作资源。
	 * @param currentIdentityProvider 当前身份入口
	 * @param actionTypeService 动作类型管理服务
	 */
	public ActionTypeController(CurrentIdentityProvider currentIdentityProvider, ActionTypeService actionTypeService) {
		this.currentIdentityProvider = currentIdentityProvider;
		this.actionTypeService = actionTypeService;
	}

	/**
	 * 分页搜索动作类型。
	 * @param q 名称或 API 名称关键字
	 * @param typeId 限定适用对象类型
	 * @param page 分页参数
	 * @return 分页搜索动作类型结果
	 */
	@GetMapping("/list")
	@Operation(operationId = "actionTypeList", summary = "分页搜索动作类型")
	@RequiresPermission(value = "object:action:read", label = "查看动作类型")
	@PermissionDependencies({ "object:type:read", "object:instance:read", "object:link:read" })
	public PageResponse<ActionTypeVO> list(
			@Parameter(description = "名称或 API 名称关键字") @RequestParam(defaultValue = "") String q,
			@Parameter(description = "限定适用对象类型") @RequestParam(defaultValue = "") String typeId,
			@Valid @ModelAttribute PageRequest page) {
		var result = this.actionTypeService.list(this.currentIdentityProvider.getCurrentIdentity(), q, typeId,
				page.getPage(), page.getPageSize());
		return PageResponse.success(result.items().stream().map(ActionTypeVO::from).toList(), result.total(), page);
	}

	/**
	 * 查看当前或指定版本。
	 * @param id 动作类型标识
	 * @param release 指定版本，零表示当前
	 * @return 查看当前或指定版本结果
	 */
	@GetMapping("/{id}/detail")
	@Operation(operationId = "actionTypeDetail", summary = "查看当前或指定版本")
	@RequiresPermission(value = "object:action:read", label = "查看动作类型")
	@PermissionDependencies({ "object:type:read", "object:instance:read", "object:link:read" })
	public DataResponse<ActionTypeVO> detail(@Parameter(description = "动作类型标识") @PathVariable String id,
			@Parameter(description = "指定版本，零表示当前") @RequestParam(defaultValue = "0") long release) {
		ActionTypeDTO actionType = this.actionTypeService.detail(this.currentIdentityProvider.getCurrentIdentity(), id,
				release);
		ActionTypeVO response = ActionTypeVO.from(actionType);
		return DataResponse.success(response);
	}

	/**
	 * 搜索当前可执行的动作。
	 * @param q 名称或 API 名称关键字
	 * @param typeId 限定适用对象类型
	 * @param page 分页参数
	 * @return 搜索当前可执行的动作结果
	 */
	@GetMapping("/available")
	@Operation(operationId = "objectActionAvailable", summary = "搜索当前可执行的动作")
	@RequiresPermission(value = "object:action:execute", label = "执行动作")
	@PermissionDependencies({ "object:action:read", "object:type:read", "object:instance:read", "object:link:read" })
	public PageResponse<ActionTypeVO> available(
			@Parameter(description = "名称或 API 名称关键字") @RequestParam(defaultValue = "") String q,
			@Parameter(description = "限定适用对象类型") @RequestParam(defaultValue = "") String typeId,
			@Valid @ModelAttribute PageRequest page) {
		var result = this.actionTypeService.available(this.currentIdentityProvider.getCurrentIdentity(), q, typeId,
				page.getPage(), page.getPageSize());
		return PageResponse.success(result.items().stream().map(ActionTypeVO::from).toList(), result.total(), page);
	}

	/**
	 * 查看可执行动作及核对当前版本。
	 * @param id 动作类型标识
	 * @param release 指定版本，零表示当前
	 * @return 查看可执行动作及核对当前版本结果
	 */
	@GetMapping("/{id}/available")
	@Operation(operationId = "objectActionAvailableDetail", summary = "查看可执行动作及核对当前版本")
	@RequiresPermission(value = "object:action:execute", label = "执行动作")
	@PermissionDependencies({ "object:action:read", "object:type:read", "object:instance:read", "object:link:read" })
	public DataResponse<ActionTypeVO> availableDetail(@Parameter(description = "动作类型标识") @PathVariable String id,
			@Parameter(description = "指定版本，零表示当前") @RequestParam(defaultValue = "0") long release) {
		ActionTypeDTO actionType = this.actionTypeService
			.availableDetail(this.currentIdentityProvider.getCurrentIdentity(), id, release);
		ActionTypeVO response = ActionTypeVO.from(actionType);
		return DataResponse.success(response);
	}

	/**
	 * 创建动作类型。
	 * @param body 写入参数
	 * @return 创建动作类型结果
	 */
	@PostMapping("/create")
	@Operation(operationId = "actionTypeCreate", summary = "创建动作类型")
	@RequiresPermission(value = "object:action:create", label = "创建动作类型")
	@PermissionDependencies({ "object:action:read", "object:type:read", "object:instance:read", "object:link:read" })
	public DataResponse<ActionTypeVO> create(@Valid @RequestBody ActionTypeWriteVO body) {
		ActionTypeDTO actionType = this.actionTypeService.save(this.currentIdentityProvider.getCurrentIdentity(), null,
				body.version(), body.definition().toDTO());
		ActionTypeVO response = ActionTypeVO.from(actionType);
		return DataResponse.success(response);
	}

	/**
	 * 修改动作类型。
	 * @param id 动作类型标识
	 * @param body 写入参数
	 * @return 修改动作类型结果
	 */
	@PostMapping("/{id}/update")
	@Operation(operationId = "actionTypeUpdate", summary = "修改动作类型")
	@RequiresPermission(value = "object:action:update", label = "修改动作类型")
	@PermissionDependencies({ "object:action:read", "object:type:read", "object:instance:read", "object:link:read" })
	public DataResponse<ActionTypeVO> update(@Parameter(description = "动作类型标识") @PathVariable String id,
			@Valid @RequestBody ActionTypeWriteVO body) {
		ActionTypeDTO actionType = this.actionTypeService.save(this.currentIdentityProvider.getCurrentIdentity(), id,
				body.version(), body.definition().toDTO());
		ActionTypeVO response = ActionTypeVO.from(actionType);
		return DataResponse.success(response);
	}

	/**
	 * 移除未使用的动作类型。
	 * @param id 动作类型标识
	 * @param body 写入参数
	 * @return 移除未使用的动作类型结果
	 */
	@PostMapping("/{id}/delete")
	@Operation(operationId = "actionTypeDelete", summary = "移除未使用的动作类型")
	@RequiresPermission(value = "object:action:delete", label = "删除动作类型")
	@PermissionDependencies({ "object:action:read", "object:type:read", "object:instance:read", "object:link:read" })
	public BaseResponse delete(@Parameter(description = "动作类型标识") @PathVariable String id,
			@Valid @RequestBody ObjectTypeChangeVO body) {
		this.actionTypeService.delete(this.currentIdentityProvider.getCurrentIdentity(), id, body.version());
		return BaseResponse.success();
	}

}
