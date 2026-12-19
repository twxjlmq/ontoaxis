package io.ontoaxis.aip.controller;

import io.ontoaxis.aip.dto.McpConfirmationStatusDTO;
import io.ontoaxis.aip.service.impl.McpConfirmationService;
import io.ontoaxis.aip.vo.McpConfirmationVO;
import io.ontoaxis.aip.vo.McpConfirmationDetailVO;
import io.ontoaxis.aip.vo.McpConfirmationStatusVO;
import io.ontoaxis.core.pagination.PageRequest;
import io.ontoaxis.core.security.identity.CurrentIdentityProvider;
import io.ontoaxis.core.security.permission.PermissionDependencies;
import io.ontoaxis.core.security.permission.RequiresPermission;
import io.ontoaxis.object.vo.ActionRequestVO;
import io.ontoaxis.object.vo.ActionResultVO;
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
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 当前登录人核对和处理个人令牌发起的动作。不接收调用方重传的命令或审批参数。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@RestController
@RequestMapping("/api/aip/mcp/confirmations")
@Tag(name = "McpConfirmation", description = "本人确认 MCP 动作")
public class McpConfirmationController {

	private final CurrentIdentityProvider identities;

	private final McpConfirmationService confirmations;

	/** 注入登录人身份和确认服务。 */
	public McpConfirmationController(CurrentIdentityProvider identities, McpConfirmationService confirmations) {
		this.identities = identities;
		this.confirmations = confirmations;
	}

	/**
	 * @return 本人的待确认请求分页
	 */
	@GetMapping
	@Operation(operationId = "mcpConfirmationList", summary = "查询本人待确认的 MCP 动作")
	@RequiresPermission(value = "mcp:action:execute", label = "确认 MCP 动作")
	@PermissionDependencies({ "object:action:execute", "object:action:read", "object:type:read", "object:instance:read",
			"object:link:read" })
	public PageResponse<McpConfirmationVO> list(@Valid @ModelAttribute PageRequest page) {
		var items = confirmations.list(identities.getCurrentIdentity(), page.getPage(), page.getPageSize());
		return PageResponse.success(items.items().stream().map(McpConfirmationVO::from).toList(), items.total(), page);
	}

	/**
	 * @return 原始输入及本次预检的变更
	 */
	@GetMapping("/{id}")
	@Operation(operationId = "mcpConfirmationDetail", summary = "查看本人待确认的 MCP 动作变更")
	@RequiresPermission(value = "mcp:action:execute", label = "确认 MCP 动作")
	@PermissionDependencies({ "object:action:execute", "object:action:read", "object:type:read", "object:instance:read",
			"object:link:read" })
	public DataResponse<McpConfirmationDetailVO> detail(@Parameter(description = "确认标识") @PathVariable String id) {
		var result = confirmations.detail(identities.getCurrentIdentity(), id);
		var command = result.request();
		var request = new ActionRequestVO(command.requestId(), command.version(), command.objectId(),
				command.objectVersion(), command.targetId(), command.targetVersion(), command.linkId(),
				command.linkVersion(), command.values(), null);
		return DataResponse.success(new McpConfirmationDetailVO(McpConfirmationVO.from(result.confirmation()), request,
				ActionResultVO.from(result.preview())));
	}

	/**
	 * @return 原动作执行或审批状态
	 */
	@PostMapping("/{id}/confirm")
	@Operation(operationId = "mcpConfirmationConfirm", summary = "本人确认 MCP 动作并提交")
	@RequiresPermission(value = "mcp:action:execute", label = "确认 MCP 动作")
	@PermissionDependencies({ "object:action:execute", "object:action:read", "object:type:read", "object:instance:read",
			"object:link:read" })
	public DataResponse<McpConfirmationStatusVO> confirm(@Parameter(description = "确认标识") @PathVariable String id) {
		McpConfirmationStatusDTO mcpConfirmationStatus = confirmations.confirm(identities.getCurrentIdentity(), id);
		McpConfirmationStatusVO response = McpConfirmationStatusVO.from(mcpConfirmationStatus);
		return DataResponse.success(response);
	}

	/**
	 * @return 本次拒绝结果
	 */
	@PostMapping("/{id}/reject")
	@Operation(operationId = "mcpConfirmationReject", summary = "拒绝本人待确认的 MCP 动作")
	@RequiresPermission(value = "mcp:action:execute", label = "确认 MCP 动作")
	@PermissionDependencies({ "object:action:execute", "object:action:read", "object:type:read", "object:instance:read",
			"object:link:read" })
	public DataResponse<McpConfirmationStatusVO> reject(@Parameter(description = "确认标识") @PathVariable String id) {
		McpConfirmationStatusDTO mcpConfirmationStatus = confirmations.reject(identities.getCurrentIdentity(), id);
		McpConfirmationStatusVO response = McpConfirmationStatusVO.from(mcpConfirmationStatus);
		return DataResponse.success(response);
	}

}
