package io.ontoaxis.object.controller;

import jakarta.validation.Valid;

import io.ontoaxis.core.pagination.AccessPage;
import io.ontoaxis.core.pagination.PageRequest;
import io.ontoaxis.core.security.identity.CurrentIdentityProvider;
import io.ontoaxis.core.security.permission.PermissionDependencies;
import io.ontoaxis.core.security.permission.RequiresPermission;
import io.ontoaxis.object.dto.ObjectSyncRunDTO;
import io.ontoaxis.object.service.impl.ObjectSyncService;
import io.ontoaxis.object.vo.ObjectSyncRequestVO;
import io.ontoaxis.object.vo.ObjectSyncRunVO;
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
import org.springframework.web.bind.annotation.RestController;

/**
 * 负责人查看运行历史、试算差异和执行全量对象同步。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@RestController
@RequestMapping("/api/object/sync/{typeId}")
@Tag(name = "objectSync", description = "对象实例同步")
public class ObjectSyncController {

	private final CurrentIdentityProvider currentIdentityProvider;

	private final ObjectSyncService objectSyncService;

	/**
	 * 从受信会话解析负责人。
	 * @param currentIdentityProvider 当前会话身份来源
	 * @param objectSyncService 同步业务入口
	 */
	public ObjectSyncController(CurrentIdentityProvider currentIdentityProvider, ObjectSyncService objectSyncService) {
		this.currentIdentityProvider = currentIdentityProvider;
		this.objectSyncService = objectSyncService;
	}

	/**
	 * 仅查询所属类型的运行历史。
	 * @param typeId 对象类型标识
	 * @param page 统一分页参数
	 * @return 已授权的运行历史页
	 */
	@GetMapping("/list")
	@Operation(operationId = "objectSyncList", summary = "查看对象同步记录")
	@RequiresPermission(value = "object:sync:read", label = "查看对象同步记录")
	@PermissionDependencies({ "object:type:read" })
	public PageResponse<ObjectSyncRunVO> list(@Parameter(description = "对象类型标识") @PathVariable String typeId,
			@Valid @ModelAttribute PageRequest page) {
		AccessPage<ObjectSyncRunDTO> result = this.objectSyncService
			.list(this.currentIdentityProvider.getCurrentIdentity(), typeId, page.getPage(), page.getPageSize());
		return PageResponse.success(result.items().stream().map(ObjectSyncRunVO::from).toList(), result.total(), page);
	}

	/**
	 * 新运行重新读取来源，相同请求号只返回已有结果。
	 * @param typeId 对象类型标识
	 * @param body 同步方式、版本与幂等请求号
	 * @return 含质量结论的运行结果
	 */
	@PostMapping("/run")
	@Operation(operationId = "objectSyncRun", summary = "执行对象全量或增量同步，或预览对应差异")
	@RequiresPermission(value = "object:sync:execute", label = "执行对象同步")
	@PermissionDependencies({ "object:sync:read", "object:type:read", "dataset:definition:read",
			"dataset:definition:execute", "pipeline:flow:read", "dataconnection:data-source:read",
			"dataconnection:data-source:execute" })
	public DataResponse<ObjectSyncRunVO> syncObjects(@Parameter(description = "对象类型标识") @PathVariable String typeId,
			@Valid @RequestBody ObjectSyncRequestVO body) {
		ObjectSyncRunDTO objectSyncRunResult = this.objectSyncService.syncObjects(
				this.currentIdentityProvider.getCurrentIdentity(), typeId, body.release(), body.runId(), body.preview(),
				body.retryOf(), body.cursorField());
		ObjectSyncRunVO response = ObjectSyncRunVO.from(objectSyncRunResult);
		return DataResponse.success(response);
	}

	/**
	 * 已经结束的运行保持原状态。
	 * @param typeId 对象类型标识
	 * @param runId 同步运行标识
	 * @return 取消后实际状态
	 */
	@PostMapping("/{runId}/cancel")
	@Operation(operationId = "objectSyncCancel", summary = "取消对象同步")
	@RequiresPermission(value = "object:sync:execute", label = "执行对象同步")
	@PermissionDependencies({ "object:sync:read", "object:type:read", "dataset:definition:read",
			"dataset:definition:execute", "pipeline:flow:read", "dataconnection:data-source:read",
			"dataconnection:data-source:execute" })
	public DataResponse<ObjectSyncRunVO> cancel(@Parameter(description = "对象类型标识") @PathVariable String typeId,
			@Parameter(description = "同步运行标识") @PathVariable String runId) {
		ObjectSyncRunDTO objectSyncRun = this.objectSyncService
			.cancel(this.currentIdentityProvider.getCurrentIdentity(), typeId, runId);
		ObjectSyncRunVO response = ObjectSyncRunVO.from(objectSyncRun);
		return DataResponse.success(response);
	}

}
