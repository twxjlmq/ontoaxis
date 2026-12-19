package io.ontoaxis.object.controller;

import io.ontoaxis.core.pagination.PageRequest;
import io.ontoaxis.core.security.identity.CurrentIdentityProvider;
import io.ontoaxis.core.service.ComponentExecution;
import io.ontoaxis.core.vo.ComponentOriginVO;
import io.ontoaxis.core.security.permission.PermissionDependencies;
import io.ontoaxis.core.security.permission.RequiresPermission;
import io.ontoaxis.object.dto.ActionResultDTO;
import io.ontoaxis.object.dto.ActionRunDTO;
import io.ontoaxis.object.service.impl.ActionTransactionService;
import io.ontoaxis.object.service.impl.DefaultActionExecutionService;
import io.ontoaxis.object.vo.ActionRequestVO;
import io.ontoaxis.object.vo.ActionResultVO;
import io.ontoaxis.object.vo.ActionRunVO;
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
 * 对象动作预览、执行及原请求状态查询。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@RestController
@RequestMapping("/api/object/action")
@Tag(name = "ActionExecution", description = "动作预检、提交与历史")
public class ActionExecutionController {

	private final ComponentExecution componentExecution;

	private final CurrentIdentityProvider identity;

	private final ActionTransactionService transactions;

	private final DefaultActionExecutionService execution;

	/**
	 * @param identity 当前可信身份
	 * @param transactions 只读预览及历史
	 * @param execution 命令及执行结果
	 * @param componentExecution 组件来源校验及执行追踪
	 */
	public ActionExecutionController(CurrentIdentityProvider identity, ActionTransactionService transactions,
			DefaultActionExecutionService execution, ComponentExecution componentExecution) {
		this.componentExecution = componentExecution;
		this.identity = identity;
		this.transactions = transactions;
		this.execution = execution;
	}

	/**
	 * @param id 动作标识
	 * @param body 动作请求
	 * @return 当前可见的变更预览
	 */
	@PostMapping("/{id}/preview")
	@Operation(operationId = "actionExecutionPreview", summary = "预检查提交条件与变更结果")
	@RequiresPermission(value = "object:action:execute", label = "执行动作")
	@PermissionDependencies({ "object:action:read", "object:type:read", "object:instance:read", "object:link:read" })
	public DataResponse<ActionResultVO> preview(@Parameter(description = "动作标识") @PathVariable String id,
			@Valid @RequestBody ActionRequestVO body) {
		ActionResultDTO actionResult = transactions.preview(identity.getCurrentIdentity(), id, body.toDTO());
		ActionResultVO response = ActionResultVO.from(actionResult);
		return DataResponse.success(response);
	}

	/**
	 * @param id 动作标识
	 * @param body 动作请求
	 * @return 执行结论或待审记录
	 */
	@PostMapping("/{id}/execute")
	@Operation(operationId = "actionExecutionExecute", summary = "提交动作",
			description = "请求 UUID 在操作历史保留期间全局唯一。同一人重试须保持动作、版本、目标及参数不变。冲突返回 409，超时后可按请求标识查询。")
	@RequiresPermission(value = "object:action:execute", label = "执行动作")
	@PermissionDependencies({ "object:action:read", "object:type:read", "object:instance:read", "object:link:read" })
	public DataResponse<ActionRunVO> execute(@Parameter(description = "动作标识") @PathVariable String id,
			@Valid @RequestBody ActionRequestVO body) {
		var actor = this.identity.getCurrentIdentity();
		var result = this.componentExecution.call(actor, ComponentOriginVO.from(body.origin()), "ACTION", id,
				body.version(), () -> this.execution.execute(actor, id, body.toDTO()));
		return DataResponse.success(ActionRunVO.from(result));
	}

	/**
	 * @param actionId 限定动作类型
	 * @param objectId 限定来源对象
	 * @param page 分页条件
	 * @return 当前发起人的执行记录
	 */
	@GetMapping("/runs")
	@Operation(operationId = "actionExecutionRuns", summary = "分页查询动作历史")
	@RequiresPermission(value = "object:action:read", label = "查看动作类型")
	@PermissionDependencies({ "object:type:read", "object:instance:read", "object:link:read" })
	public PageResponse<ActionRunVO> runs(
			@Parameter(description = "动作标识") @RequestParam(defaultValue = "") String actionId,
			@Parameter(description = "对象标识") @RequestParam(defaultValue = "") String objectId,
			@Valid @ModelAttribute PageRequest page) {
		var result = transactions.history(identity.getCurrentIdentity(), actionId, objectId, page.getPage(),
				page.getPageSize());
		return PageResponse.success(result.items().stream().map(ActionRunVO::from).toList(), result.total(), page);
	}

	/**
	 * @param requestId 原动作请求标识
	 * @return 当前执行结论
	 */
	@GetMapping("/runs/{requestId}")
	@Operation(operationId = "actionExecutionRun", summary = "按请求标识查询动作结果")
	@RequiresPermission(value = "object:action:read", label = "查看动作类型")
	@PermissionDependencies({ "object:type:read", "object:instance:read", "object:link:read" })
	public DataResponse<ActionRunVO> getActionResult(
			@Parameter(description = "动作请求标识") @PathVariable String requestId) {
		ActionRunDTO actionRun = execution.detail(identity.getCurrentIdentity(), requestId);
		ActionRunVO response = ActionRunVO.from(actionRun);
		return DataResponse.success(response);
	}

}
