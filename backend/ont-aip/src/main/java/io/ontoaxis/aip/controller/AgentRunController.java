package io.ontoaxis.aip.controller;

import java.io.IOException;
import java.util.Map;

import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;

import io.ontoaxis.aip.dto.AgentRunDTO;
import io.ontoaxis.aip.service.impl.AgentRunService;
import io.ontoaxis.aip.vo.AgentAnswerVO;
import io.ontoaxis.aip.vo.AgentRunVO;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.security.identity.CurrentIdentityProvider;
import io.ontoaxis.core.service.ComponentExecution;
import io.ontoaxis.core.vo.ComponentOriginVO;
import io.ontoaxis.core.security.permission.PermissionDependencies;
import io.ontoaxis.core.security.permission.RequiresPermission;
import io.ontoaxis.web.web.DataResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import tools.jackson.databind.json.JsonMapper;

import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Studio 编辑器试聊及发布助手的统一执行入口。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@RestController
@RequestMapping("/api/aip/agent/{id}")
@Tag(name = "AgentRun", description = "助手执行")
public class AgentRunController {

	private static final JsonMapper JSON = new JsonMapper();

	private final ComponentExecution componentExecution;

	private final CurrentIdentityProvider currentIdentityProvider;

	private final AgentRunService agentRunService;

	/**
	 * @param currentIdentityProvider 登录主体
	 * @param agentRunService 助手运行入口
	 * @param componentExecution 组件来源校验及执行追踪
	 */
	public AgentRunController(CurrentIdentityProvider currentIdentityProvider, AgentRunService agentRunService,
			ComponentExecution componentExecution) {
		this.componentExecution = componentExecution;
		this.currentIdentityProvider = currentIdentityProvider;
		this.agentRunService = agentRunService;
	}

	/**
	 * @param id 当前助手
	 * @param body 本轮授权范围与问题
	 * @return 答复、引用和步骤
	 */
	@PostMapping("/run")
	@Operation(operationId = "aipAgentRun", summary = "试聊或运行发布助手")
	@RequiresPermission(value = "aip:agent:execute", label = "运行助手")
	@PermissionDependencies({ "aip:agent:read", "system:llm-provider:execute" })
	public DataResponse<AgentAnswerVO> runAgent(@Parameter(description = "助手标识") @PathVariable String id,
			@Valid @RequestBody AgentRunVO body) {
		var actor = this.currentIdentityProvider.getCurrentIdentity();
		var answer = this.componentExecution.call(actor, ComponentOriginVO.from(body.origin()), "AGENT", id,
				body.release(), () -> this.agentRunService.runAgent(actor, id, body.toDTO()));
		return DataResponse.success(AgentAnswerVO.from(answer));
	}

	/**
	 * 同步写出，保持当前身份和授权。未完成的工具不发送参数，最后一帧才是可操作的结果。
	 * @param id 助手标识
	 * @param body 本轮输入
	 * @param response 有界增量响应
	 */
	@PostMapping(value = "/stream", produces = "application/x-ndjson")
	@Operation(operationId = "aipAgentStream", summary = "增量接收助手答复")
	@RequiresPermission(value = "aip:agent:execute", label = "运行助手")
	@PermissionDependencies({ "aip:agent:read", "system:llm-provider:execute" })
	public void stream(@Parameter(description = "助手标识") @PathVariable String id, @Valid @RequestBody AgentRunVO body,
			HttpServletResponse response) {
		response.setHeader("X-Accel-Buffering", "no");
		try {
			var actor = this.currentIdentityProvider.getCurrentIdentity();
			var answer = this.componentExecution.call(actor, ComponentOriginVO.from(body.origin()), "AGENT", id,
					body.release(), () -> {
						AgentRunDTO input = body.toDTO();
						return this.agentRunService.runAgent(actor, id, input, text -> frame(response, "delta", text));
					});
			frame(response, "result", AgentAnswerVO.from(answer));
		}
		catch (BusinessException failure) {
			if (!response.isCommitted())
				throw failure;
			if (!"AGENT_CANCELLED".equals(failure.code()))
				frame(response, "error", "回答未完成，请核对模型和授权后重新发起");
		}
	}

	/** 写出失败即通知上游终止，不重试计费请求。 */
	private void frame(HttpServletResponse response, String type, Object value) {
		try {
			if (!response.isCommitted())
				response.setContentType("application/x-ndjson;charset=UTF-8");
			var output = response.getOutputStream();
			output.write(JSON.writeValueAsBytes(Map.of(type, value)));
			output.write('\n');
			output.flush();
		}
		catch (IOException failure) {
			throw new BusinessException(499, "AGENT_CANCELLED", "已停止接收助手答复");
		}
	}

}
