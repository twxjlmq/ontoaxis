package io.ontoaxis.aip.controller;

import jakarta.validation.Valid;

import io.ontoaxis.aip.dto.AgentAnswerDTO;
import io.ontoaxis.aip.dto.AgentFunctionDTO;
import io.ontoaxis.aip.service.impl.AgentFunctionService;
import io.ontoaxis.aip.vo.AgentAnswerVO;
import io.ontoaxis.aip.vo.AgentFunctionConfigVO;
import io.ontoaxis.aip.vo.AgentFunctionVO;
import io.ontoaxis.aip.vo.AgentRunVO;
import io.ontoaxis.core.security.identity.CurrentIdentityProvider;
import io.ontoaxis.core.security.permission.PermissionDependencies;
import io.ontoaxis.core.security.permission.RequiresPermission;
import io.ontoaxis.web.web.DataResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 将指定发布版本的助手开放为只读函数。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@RestController
@RequestMapping("/api/aip/agent/{id}/function")
@Tag(name = "AgentFunction", description = "助手函数")
public class AgentFunctionController {

	private final CurrentIdentityProvider currentIdentityProvider;

	private final AgentFunctionService agentFunctionService;

	/**
	 * @param currentIdentityProvider 当前主体
	 * @param agentFunctionService 函数发布与执行
	 */
	public AgentFunctionController(CurrentIdentityProvider currentIdentityProvider,
			AgentFunctionService agentFunctionService) {
		this.currentIdentityProvider = currentIdentityProvider;
		this.agentFunctionService = agentFunctionService;
	}

	/**
	 * @param id 助手标识
	 * @param release 发布版本
	 * @return 函数状态及变量签名
	 */
	@GetMapping
	@Operation(operationId = "aipAgentFunction", summary = "查看已发布助手的函数签名")
	@RequiresPermission(value = "aip:agent:read", label = "查看助手")
	public DataResponse<AgentFunctionVO> describe(@Parameter(description = "助手标识") @PathVariable String id,
			@Parameter(description = "发布版本") @RequestParam long release) {
		AgentFunctionDTO agentFunction = this.agentFunctionService
			.describe(this.currentIdentityProvider.getCurrentIdentity(), id, release);
		AgentFunctionVO response = AgentFunctionVO.from(agentFunction);
		return DataResponse.success(response);
	}

	/**
	 * @param id 助手标识
	 * @param body 指定发布版本与目标状态
	 * @return 当前函数状态及变量签名
	 */
	@PostMapping("/configure")
	@Operation(operationId = "aipAgentFunctionConfigure", summary = "启停指定版本的助手函数")
	@RequiresPermission(value = "aip:agent:publish", label = "发布助手")
	@PermissionDependencies("aip:agent:read")
	public DataResponse<AgentFunctionVO> configure(@Parameter(description = "助手标识") @PathVariable String id,
			@Valid @RequestBody AgentFunctionConfigVO body) {
		AgentFunctionDTO agentFunction = this.agentFunctionService
			.configure(this.currentIdentityProvider.getCurrentIdentity(), id, body.release(), body.enabled());
		AgentFunctionVO response = AgentFunctionVO.from(agentFunction);
		return DataResponse.success(response);
	}

	/**
	 * @param id 助手标识
	 * @param body 指定版本和已确认的外发内容
	 * @return 回答、依据和可见的文本变量
	 */
	@PostMapping("/call")
	@Operation(operationId = "aipAgentFunctionCall", summary = "调用已启用的助手函数")
	@RequiresPermission(value = "aip:agent:execute", label = "运行助手")
	@PermissionDependencies({ "aip:agent:read", "system:llm-provider:execute" })
	public DataResponse<AgentAnswerVO> call(@Parameter(description = "助手标识") @PathVariable String id,
			@Valid @RequestBody AgentRunVO body) {
		AgentAnswerDTO agentAnswer = this.agentFunctionService.invoke(this.currentIdentityProvider.getCurrentIdentity(),
				id, body.toDTO());
		AgentAnswerVO response = AgentAnswerVO.from(agentAnswer);
		return DataResponse.success(response);
	}

}
