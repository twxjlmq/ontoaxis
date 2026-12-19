package io.ontoaxis.aip.controller;

import jakarta.validation.Valid;

import io.ontoaxis.aip.dto.ChatPreviewDTO;
import io.ontoaxis.aip.service.impl.ChatActionService;
import io.ontoaxis.aip.vo.ChatActionVO;
import io.ontoaxis.aip.vo.ChatConfirmVO;
import io.ontoaxis.aip.vo.ChatPreviewVO;
import io.ontoaxis.core.security.identity.CurrentIdentityProvider;
import io.ontoaxis.core.security.permission.PermissionDependencies;
import io.ontoaxis.core.security.permission.RequiresPermission;
import io.ontoaxis.object.dto.ActionRunDTO;
import io.ontoaxis.object.vo.ActionRunVO;
import io.ontoaxis.web.web.DataResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;

import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 会话内的动作预检和用户确认。正式执行与审批由对象模块负责。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@RestController
@RequestMapping("/api/aip/chat/{id}/action/{actionId}")
@Tag(name = "ChatAction", description = "智能助手动作建议")
public class ChatActionController {

	private final CurrentIdentityProvider currentIdentityProvider;

	private final ChatActionService chatActionService;

	/**
	 * @param currentIdentityProvider 当前请求身份
	 * @param chatActionService 会话动作
	 */
	public ChatActionController(CurrentIdentityProvider currentIdentityProvider, ChatActionService chatActionService) {
		this.currentIdentityProvider = currentIdentityProvider;
		this.chatActionService = chatActionService;
	}

	/**
	 * @param id 本人会话
	 * @param actionId 指定动作
	 * @param body 待校验的动作建议
	 * @return 动作影响及短期确认凭证
	 */
	@PostMapping("/preview")
	@Operation(operationId = "aipChatActionPreview", summary = "预检会话中的动作")
	@RequiresPermission(value = "aip:chat:execute", label = "执行问答")
	@PermissionDependencies({ "aip:chat:read", "object:action:read", "object:action:execute", "object:type:read",
			"object:instance:read", "object:link:read" })
	public DataResponse<ChatPreviewVO> preview(@Parameter(description = "会话标识") @PathVariable String id,
			@Parameter(description = "动作标识") @PathVariable String actionId, @Valid @RequestBody ChatActionVO body) {
		ChatPreviewDTO chatPreview = this.chatActionService.preview(this.currentIdentityProvider.getCurrentIdentity(),
				id, actionId, body.toDTO());
		ChatPreviewVO response = ChatPreviewVO.from(chatPreview);
		return DataResponse.success(response);
	}

	/**
	 * @param id 本人会话
	 * @param actionId 指定动作
	 * @param body 原始建议和本人确认凭证
	 * @return 正式动作记录，含待审核状态
	 */
	@PostMapping("/confirm")
	@Operation(operationId = "aipChatActionConfirm", summary = "确认并提交会话中的动作")
	@RequiresPermission(value = "aip:chat:execute", label = "执行问答")
	@PermissionDependencies({ "aip:chat:read", "object:action:read", "object:action:execute", "object:type:read",
			"object:instance:read", "object:link:read" })
	public DataResponse<ActionRunVO> confirm(@Parameter(description = "会话标识") @PathVariable String id,
			@Parameter(description = "动作标识") @PathVariable String actionId, @Valid @RequestBody ChatConfirmVO body) {
		ActionRunDTO actionRun = this.chatActionService.confirm(this.currentIdentityProvider.getCurrentIdentity(), id,
				actionId, body.proposal().toDTO(), body.token(), body.confirmed());
		ActionRunVO response = ActionRunVO.from(actionRun);
		return DataResponse.success(response);
	}

}
