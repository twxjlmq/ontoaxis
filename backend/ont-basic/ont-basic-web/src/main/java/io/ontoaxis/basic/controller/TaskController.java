package io.ontoaxis.basic.controller;

import io.ontoaxis.basic.vo.TaskVO;
import io.ontoaxis.core.pagination.PageRequest;
import io.ontoaxis.core.security.identity.CurrentIdentityProvider;
import io.ontoaxis.core.security.permission.RequiresPermission;
import io.ontoaxis.web.dto.TaskDTO;
import io.ontoaxis.web.service.TaskManagementService;
import io.ontoaxis.web.task.TaskState;
import io.ontoaxis.web.web.PageResponse;
import io.ontoaxis.web.web.DataResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.ontoaxis.basic.vo.TaskSubmissionVO;
import io.ontoaxis.basic.vo.TaskVersionVO;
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

/** 仅访问本人任务，执行身份不可由请求指定。 */
@RestController
@Tag(name = "task", description = "任务管理")
@RequestMapping("/api/system/task")
public class TaskController {

	private final TaskManagementService tasks;

	private final CurrentIdentityProvider identities;

	public TaskController(TaskManagementService tasks, CurrentIdentityProvider identities) {
		this.tasks = tasks;
		this.identities = identities;
	}

	/** 查看本人任务。 */
	@GetMapping("/list")
	@Operation(operationId = "taskList", summary = "按状态分页查询本人任务")
	@RequiresPermission(value = "system:task:read", label = "查看任务")
	public PageResponse<TaskVO> list(@Parameter(description = "任务状态") @RequestParam(required = false) TaskState state,
			@Valid @ModelAttribute PageRequest page) {
		var data = this.tasks.list(this.identities.getCurrentIdentity(), state, page.getPage(), page.getPageSize());
		return PageResponse.success(data.items().stream().map(TaskVO::fromDTO).toList(), data.total(), page);
	}

	/** 查询任务详情与执行日志。 */
	@GetMapping("/{id}/detail")
	@Operation(operationId = "taskDetail", summary = "查看本人任务详情")
	@RequiresPermission(value = "system:task:read", label = "查看任务")
	public DataResponse<TaskVO> detail(@Parameter(description = "任务标识") @PathVariable String id) {
		TaskDTO taskResult = this.tasks.detail(this.identities.getCurrentIdentity(), id);
		TaskVO response = TaskVO.fromDTO(taskResult);
		return DataResponse.success(response);
	}

	/** 创建只读目录检查。 */
	@PostMapping("/directory-check")
	@Operation(operationId = "taskDirectoryCheck", summary = "检查本人目录连接")
	@RequiresPermission(value = "system:task:create", label = "检查目录连接")
	public DataResponse<TaskVO> check(@RequestBody @Valid TaskSubmissionVO request) {
		TaskDTO taskResult = this.tasks.submit(this.identities.getCurrentIdentity(), "access.directory-check",
				request.requestKey());
		TaskVO response = TaskVO.fromDTO(taskResult);
		return DataResponse.success(response);
	}

	/** 重试本人失败任务。 */
	@PostMapping("/{id}/retry")
	@Operation(operationId = "taskRetry", summary = "重试本人失败任务")
	@RequiresPermission(value = "system:task:update", label = "重试或终止任务")
	public DataResponse<TaskVO> retry(@Parameter(description = "任务标识") @PathVariable String id,
			@Valid @RequestBody TaskVersionVO request) {
		TaskDTO taskResult = this.tasks.change(this.identities.getCurrentIdentity(), id, request.version(), true);
		TaskVO response = TaskVO.fromDTO(taskResult);
		return DataResponse.success(response);
	}

	/** 申请终止本人任务。 */
	@PostMapping("/{id}/cancel")
	@Operation(operationId = "taskCancel", summary = "申请终止本人任务")
	@RequiresPermission(value = "system:task:update", label = "重试或终止任务")
	public DataResponse<TaskVO> cancel(@Parameter(description = "任务标识") @PathVariable String id,
			@Valid @RequestBody TaskVersionVO request) {
		TaskDTO taskResult = this.tasks.change(this.identities.getCurrentIdentity(), id, request.version(), false);
		TaskVO response = TaskVO.fromDTO(taskResult);
		return DataResponse.success(response);
	}

}
