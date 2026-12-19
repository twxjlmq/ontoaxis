package io.ontoaxis.aip.controller;

import jakarta.validation.Valid;

import io.ontoaxis.aip.dto.ChatDetailDTO;
import io.ontoaxis.aip.service.impl.ChatService;
import io.ontoaxis.aip.vo.ChatAskVO;
import io.ontoaxis.aip.vo.ChatCreateVO;
import io.ontoaxis.aip.vo.ChatDetailVO;
import io.ontoaxis.aip.vo.ChatSummaryVO;
import io.ontoaxis.aip.vo.ChatVersionVO;
import io.ontoaxis.core.pagination.PageRequest;
import io.ontoaxis.core.security.identity.CurrentIdentityProvider;
import io.ontoaxis.core.security.permission.PermissionDependencies;
import io.ontoaxis.core.security.permission.RequiresPermission;
import io.ontoaxis.web.web.BaseResponse;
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
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 本人会话、知识检索与受控模型问答。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@RestController
@RequestMapping("/api/aip/chat")
@Tag(name = "Chat", description = "智能助手会话")
public class ChatController {

	private final CurrentIdentityProvider currentIdentityProvider;

	private final ChatService chatService;

	/**
	 * @param currentIdentityProvider 当前受信主体
	 * @param chatService 会话编排
	 */
	public ChatController(CurrentIdentityProvider currentIdentityProvider, ChatService chatService) {
		this.currentIdentityProvider = currentIdentityProvider;
		this.chatService = chatService;
	}

	/**
	 * @param q 标题关键字
	 * @param page 分页参数
	 * @return 本人会话列表
	 */
	@GetMapping("/list")
	@Operation(operationId = "aipChatList", summary = "搜索本人会话")
	@RequiresPermission(value = "aip:chat:read", label = "查看会话")
	public PageResponse<ChatSummaryVO> list(@Parameter(description = "标题关键字") @RequestParam(defaultValue = "") String q,
			@Valid @ModelAttribute PageRequest page) {
		var result = this.chatService.list(this.currentIdentityProvider.getCurrentIdentity(), q, page.getPage(),
				page.getPageSize());
		return PageResponse.success(result.items().stream().map(ChatSummaryVO::from).toList(), result.total(), page);
	}

	/**
	 * @param id 会话标识
	 * @return 当前授权范围内的问答
	 */
	@GetMapping("/{id}/detail")
	@Operation(operationId = "aipChatDetail", summary = "查看会话")
	@RequiresPermission(value = "aip:chat:read", label = "查看会话")
	public DataResponse<ChatDetailVO> detail(@Parameter(description = "会话标识") @PathVariable String id) {
		ChatDetailDTO chatDetail = this.chatService.detail(this.currentIdentityProvider.getCurrentIdentity(), id);
		ChatDetailVO response = ChatDetailVO.from(chatDetail);
		return DataResponse.success(response);
	}

	/**
	 * @param body 会话标题
	 * @return 新会话
	 */
	@PostMapping("/create")
	@Operation(operationId = "aipChatCreate", summary = "新建会话")
	@RequiresPermission(value = "aip:chat:create", label = "新建会话")
	@PermissionDependencies({ "aip:chat:read" })
	public DataResponse<ChatDetailVO> create(@Valid @RequestBody ChatCreateVO body) {
		ChatDetailDTO chatDetail = this.chatService.create(this.currentIdentityProvider.getCurrentIdentity(),
				body.title());
		ChatDetailVO response = ChatDetailVO.from(chatDetail);
		return DataResponse.success(response);
	}

	/**
	 * @param id 会话标识
	 * @param body 问题和本次授权范围
	 * @return 更新后的问答
	 */
	@PostMapping("/{id}/ask")
	@Operation(operationId = "aipChatAsk", summary = "检索知识或咨询模型")
	@RequiresPermission(value = "aip:chat:execute", label = "执行问答")
	@PermissionDependencies({ "aip:chat:read" })
	public DataResponse<ChatDetailVO> ask(@Parameter(description = "会话标识") @PathVariable String id,
			@Valid @RequestBody ChatAskVO body) {
		ChatDetailDTO chatDetail = this.chatService.ask(this.currentIdentityProvider.getCurrentIdentity(), id,
				body.toDTO());
		ChatDetailVO response = ChatDetailVO.from(chatDetail);
		return DataResponse.success(response);
	}

	/**
	 * @param id 会话标识
	 * @param body 当前版本
	 * @return 删除结果
	 */
	@PostMapping("/{id}/delete")
	@Operation(operationId = "aipChatDelete", summary = "删除会话")
	@RequiresPermission(value = "aip:chat:delete", label = "删除会话")
	@PermissionDependencies({ "aip:chat:read" })
	public BaseResponse delete(@Parameter(description = "会话标识") @PathVariable String id,
			@Valid @RequestBody ChatVersionVO body) {
		this.chatService.delete(this.currentIdentityProvider.getCurrentIdentity(), id, body.version());
		return BaseResponse.success();
	}

}
