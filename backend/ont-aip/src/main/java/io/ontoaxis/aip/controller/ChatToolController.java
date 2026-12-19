package io.ontoaxis.aip.controller;

import jakarta.validation.Valid;

import io.ontoaxis.aip.service.impl.ChatToolService;
import io.ontoaxis.aip.vo.ChatFunctionVO;
import io.ontoaxis.aip.vo.ChatLinksVO;
import io.ontoaxis.core.pagination.PageRequest;
import io.ontoaxis.core.security.identity.CurrentIdentityProvider;
import io.ontoaxis.core.security.permission.PermissionDependencies;
import io.ontoaxis.core.security.permission.RequiresPermission;
import io.ontoaxis.logic.dto.LogicResultDTO;
import io.ontoaxis.logic.vo.LogicResultVO;
import io.ontoaxis.object.vo.LinkInstanceVO;
import io.ontoaxis.object.vo.ObjectInstanceVO;
import io.ontoaxis.object.vo.ObjectQueryVO;
import io.ontoaxis.web.web.DataResponse;
import io.ontoaxis.web.web.PageResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;

import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 会话内显式调用只读工具。按工具分别检查权限，不提供执行任意表达式的入口。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@RestController
@RequestMapping("/api/aip/chat/{id}")
@Tag(name = "ChatTool", description = "智能助手只读工具")
public class ChatToolController {

	private final CurrentIdentityProvider currentIdentityProvider;

	private final ChatToolService chatToolService;

	/**
	 * @param currentIdentityProvider 请求身份
	 * @param chatToolService 会话工具
	 */
	public ChatToolController(CurrentIdentityProvider currentIdentityProvider, ChatToolService chatToolService) {
		this.currentIdentityProvider = currentIdentityProvider;
		this.chatToolService = chatToolService;
	}

	/**
	 * @param id 会话标识
	 * @param typeId 对象类型
	 * @param body 范围条件
	 * @return 仅限可见实例
	 */
	@PostMapping("/objects/{typeId}")
	@Operation(operationId = "aipChatObjects", summary = "在会话内查询对象")
	@RequiresPermission(value = "aip:chat:execute", label = "执行问答")
	@PermissionDependencies({ "aip:chat:read", "object:type:read", "object:instance:read" })
	public PageResponse<ObjectInstanceVO> objects(@Parameter(description = "会话标识") @PathVariable String id,
			@Parameter(description = "对象类型标识") @PathVariable String typeId, @Valid @RequestBody ObjectQueryVO body) {
		var rows = this.chatToolService.objects(this.currentIdentityProvider.getCurrentIdentity(), id, typeId,
				body.toDTO());
		return PageResponse.success(rows.items().stream().map(ObjectInstanceVO::from).toList(), rows.total(),
				createPageRequest(body.page(), body.pageSize()));
	}

	/**
	 * @param id 会话标识
	 * @param typeId 关联类型
	 * @param body 当前关系范围
	 * @return 仅限当前有效的关联
	 */
	@PostMapping("/links/{typeId}")
	@Operation(operationId = "aipChatLinks", summary = "在会话内查询关联")
	@RequiresPermission(value = "aip:chat:execute", label = "执行问答")
	@PermissionDependencies({ "aip:chat:read", "object:type:read", "object:instance:read", "object:link:read" })
	public PageResponse<LinkInstanceVO> links(@Parameter(description = "会话标识") @PathVariable String id,
			@Parameter(description = "关联类型标识") @PathVariable String typeId, @Valid @RequestBody ChatLinksVO body) {
		var rows = this.chatToolService.links(this.currentIdentityProvider.getCurrentIdentity(), id, typeId,
				body.objectId(), body.page(), body.pageSize());
		return PageResponse.success(rows.items().stream().map(LinkInstanceVO::from).toList(), rows.total(),
				createPageRequest(body.page(), body.pageSize()));
	}

	/**
	 * @param id 会话标识
	 * @param functionId 已发布函数
	 * @param body 参数和固定版本
	 * @return 本次查询的受限函数值
	 */
	@PostMapping("/function/{functionId}")
	@Operation(operationId = "aipChatFunction", summary = "在会话内运行函数")
	@RequiresPermission(value = "aip:chat:execute", label = "执行问答")
	@PermissionDependencies({ "aip:chat:read", "logic:function:read", "logic:function:execute" })
	public DataResponse<LogicResultVO> function(@Parameter(description = "会话标识") @PathVariable String id,
			@Parameter(description = "函数标识") @PathVariable String functionId, @Valid @RequestBody ChatFunctionVO body) {
		LogicResultDTO logicResult = this.chatToolService.function(this.currentIdentityProvider.getCurrentIdentity(),
				id, functionId, body.release(), body.inputs(), body.queries());
		LogicResultVO response = LogicResultVO.from(logicResult);
		return DataResponse.success(response);
	}

	/**
	 * @param number 已校验的页码
	 * @param size 每页条数
	 * @return 标准分页响应参数
	 */
	private PageRequest createPageRequest(int number, int size) {
		var page = new PageRequest();
		page.setPage(number);
		page.setPageSize(size);
		return page;
	}

}
