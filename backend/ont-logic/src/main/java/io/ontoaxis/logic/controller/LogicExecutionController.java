package io.ontoaxis.logic.controller;

import io.ontoaxis.core.pagination.AccessPage;
import io.ontoaxis.core.pagination.PageRequest;
import io.ontoaxis.core.security.identity.CurrentIdentityProvider;
import io.ontoaxis.core.security.permission.PermissionDependencies;
import io.ontoaxis.core.security.permission.RequiresPermission;
import io.ontoaxis.logic.dto.LogicResultDTO;
import io.ontoaxis.logic.dto.LogicRunDTO;
import io.ontoaxis.logic.enums.LogicCaller;
import io.ontoaxis.logic.service.impl.DefaultFunctionRegistry;
import io.ontoaxis.logic.service.impl.LogicRunService;
import io.ontoaxis.logic.vo.LogicExecuteVO;
import io.ontoaxis.logic.vo.LogicPreviewVO;
import io.ontoaxis.logic.vo.LogicResultVO;
import io.ontoaxis.logic.vo.LogicRunVO;
import io.ontoaxis.logic.vo.LogicTestRequestVO;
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
import org.springframework.web.bind.annotation.RestController;

/**
 * Logic 工作台的试算、测试、固定版本调用和历史查询。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@RestController
@RequestMapping("/api/logic/function")
@Tag(name = "LogicExecution", description = "函数执行与调试")
public class LogicExecutionController {

	private final CurrentIdentityProvider currentIdentityProvider;

	private final DefaultFunctionRegistry defaultFunctionRegistry;

	private final LogicRunService logicRunService;

	/**
	 * @param currentIdentityProvider 当前身份
	 * @param defaultFunctionRegistry 函数执行入口
	 * @param logicRunService 运行历史
	 */
	public LogicExecutionController(CurrentIdentityProvider currentIdentityProvider,
			DefaultFunctionRegistry defaultFunctionRegistry, LogicRunService logicRunService) {
		this.currentIdentityProvider = currentIdentityProvider;
		this.defaultFunctionRegistry = defaultFunctionRegistry;
		this.logicRunService = logicRunService;
	}

	/**
	 * @param id 函数标识
	 * @param body 试算当前定义并返回逐步结果的请求
	 * @return 计算结果及运行摘要
	 */
	@PostMapping("/{id}/preview")
	@Operation(operationId = "logicExecutionPreview", summary = "试算当前定义并返回逐步结果")
	@RequiresPermission(value = "logic:function:execute", label = "执行函数")
	@PermissionDependencies("logic:function:read")
	public DataResponse<LogicResultVO> preview(@Parameter(description = "函数标识") @PathVariable String id,
			@Valid @RequestBody LogicPreviewVO body) {
		LogicResultDTO logicResult = this.defaultFunctionRegistry.preview(
				this.currentIdentityProvider.getCurrentIdentity(), id, body.version(), body.definition().toDTO(),
				body.inputs());
		LogicResultVO response = LogicResultVO.from(logicResult);
		return DataResponse.success(response);
	}

	/**
	 * @param id 函数标识
	 * @param body 运行当前定义的全部断言的请求
	 * @return 计算结果及运行摘要
	 */
	@PostMapping("/{id}/test")
	@Operation(operationId = "logicExecutionTest", summary = "运行当前定义的全部断言")
	@RequiresPermission(value = "logic:function:execute", label = "执行函数")
	@PermissionDependencies("logic:function:read")
	public DataResponse<LogicResultVO> test(@Parameter(description = "函数标识") @PathVariable String id,
			@Valid @RequestBody LogicTestRequestVO body) {
		LogicResultDTO logicResult = this.defaultFunctionRegistry
			.test(this.currentIdentityProvider.getCurrentIdentity(), id, body.version(), body.definition().toDTO());
		LogicResultVO response = LogicResultVO.from(logicResult);
		return DataResponse.success(response);
	}

	/**
	 * @param id 函数标识
	 * @param body 执行指定发布版本的请求
	 * @return 计算结果及运行摘要
	 */
	@PostMapping("/{id}/execute")
	@Operation(operationId = "logicExecutionExecute", summary = "执行指定发布版本")
	@RequiresPermission(value = "logic:function:execute", label = "执行函数")
	@PermissionDependencies("logic:function:read")
	public DataResponse<LogicResultVO> execute(@Parameter(description = "函数标识") @PathVariable String id,
			@Valid @RequestBody LogicExecuteVO body) {
		LogicResultDTO logicResult = this.defaultFunctionRegistry.execute(
				this.currentIdentityProvider.getCurrentIdentity(), id, body.release(), body.inputs(),
				LogicCaller.LOGIC);
		LogicResultVO response = LogicResultVO.from(logicResult);
		return DataResponse.success(response);
	}

	/**
	 * @param id 函数标识
	 * @param page 分页条件
	 * @return 不含参数和计算值的运行历史
	 */
	@GetMapping("/{id}/runs")
	@Operation(operationId = "logicExecutionRuns", summary = "查看函数运行历史")
	@RequiresPermission(value = "logic:function:read", label = "查看函数")
	public PageResponse<LogicRunVO> runs(@Parameter(description = "函数标识") @PathVariable String id,
			@Valid @ModelAttribute PageRequest page) {
		AccessPage<LogicRunDTO> result = this.logicRunService.list(this.currentIdentityProvider.getCurrentIdentity(),
				id, page.getPage(), page.getPageSize());
		return PageResponse.success(result.items().stream().map(LogicRunVO::from).toList(), result.total(), page);
	}

}
