package io.ontoaxis.object.controller;

import jakarta.validation.Valid;
import io.ontoaxis.core.security.identity.CurrentIdentityProvider;
import io.ontoaxis.core.security.permission.PermissionDependencies;
import io.ontoaxis.core.security.permission.RequiresPermission;
import io.ontoaxis.object.dto.ObjectScheduleDTO;
import io.ontoaxis.object.service.impl.ObjectScheduleService;
import io.ontoaxis.object.vo.ObjectScheduleVO;
import io.ontoaxis.object.vo.ObjectScheduleWriteVO;
import io.ontoaxis.web.web.DataResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 按类型读取或修改同步周期。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@RestController
@RequestMapping("/api/object/instance/{typeId}/schedule")
@Tag(name = "objectSchedule", description = "定时对象同步")
public class ObjectScheduleController {

	private final CurrentIdentityProvider currentIdentityProvider;

	private final ObjectScheduleService objectScheduleService;

	/**
	 * 从可信入口确定计划所有者。
	 * @param currentIdentityProvider 当前会话身份提供器
	 * @param objectScheduleService 定时计划管理
	 */
	public ObjectScheduleController(CurrentIdentityProvider currentIdentityProvider,
			ObjectScheduleService objectScheduleService) {
		this.currentIdentityProvider = currentIdentityProvider;
		this.objectScheduleService = objectScheduleService;
	}

	/**
	 * 查询当前同步周期。
	 * @param typeId 对象类型标识
	 * @return 当前配置或默认关闭状态
	 */
	@GetMapping
	@Operation(operationId = "objectScheduleGet", summary = "查询对象同步计划")
	@RequiresPermission(value = "object:sync:read", label = "查看对象同步记录")
	@PermissionDependencies({ "object:type:read" })
	public DataResponse<ObjectScheduleVO> getObjectSchedule(
			@Parameter(description = "类型标识") @PathVariable String typeId) {
		ObjectScheduleDTO objectSchedule = objectScheduleService
			.getObjectSchedule(currentIdentityProvider.getCurrentIdentity(), typeId);
		ObjectScheduleVO response = ObjectScheduleVO.from(objectSchedule);
		return DataResponse.success(response);
	}

	/**
	 * 新设、调整或关闭同步计划。
	 * @param typeId 对象类型标识
	 * @param request 经入口校验的请求
	 * @return 更新后的计划
	 */
	@PostMapping("/update")
	@Operation(operationId = "objectScheduleUpdate", summary = "修改对象同步计划")
	@RequiresPermission(value = "object:sync:execute", label = "执行对象同步")
	@PermissionDependencies({ "object:sync:read", "object:type:read", "dataset:definition:read",
			"dataset:definition:execute", "pipeline:flow:read", "dataconnection:data-source:read",
			"dataconnection:data-source:execute" })
	public DataResponse<ObjectScheduleVO> update(@Parameter(description = "类型标识") @PathVariable String typeId,
			@Valid @RequestBody ObjectScheduleWriteVO request) {
		ObjectScheduleDTO objectSchedule = objectScheduleService.save(currentIdentityProvider.getCurrentIdentity(),
				typeId, request.release(), request.version(), request.intervalMinutes());
		ObjectScheduleVO response = ObjectScheduleVO.from(objectSchedule);
		return DataResponse.success(response);
	}

}
