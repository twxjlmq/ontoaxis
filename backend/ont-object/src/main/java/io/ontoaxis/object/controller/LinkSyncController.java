package io.ontoaxis.object.controller;

import io.ontoaxis.core.pagination.PageRequest;
import io.ontoaxis.core.security.identity.CurrentIdentityProvider;
import io.ontoaxis.core.security.permission.PermissionDependencies;
import io.ontoaxis.core.security.permission.RequiresPermission;
import io.ontoaxis.object.dto.LinkSyncRunDTO;
import io.ontoaxis.object.service.impl.LinkSyncService;
import io.ontoaxis.object.vo.LinkInstanceVO;
import io.ontoaxis.object.vo.LinkSyncRequestVO;
import io.ontoaxis.object.vo.LinkSyncRunVO;
import io.ontoaxis.object.vo.ObjectTypeChangeVO;
import io.ontoaxis.web.web.BaseResponse;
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
 * 关联实例同步和浏览。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@RestController
@RequestMapping("/api/object/link")
@Tag(name = "LinkSync", description = "关联实例同步和浏览")
public class LinkSyncController {

	private final CurrentIdentityProvider currentIdentityProvider;

	private final LinkSyncService linkSyncService;

	/**
	 * 使用当前可信身份访问关联资源。
	 * @param currentIdentityProvider 当前身份入口
	 * @param linkSyncService 关联实例同步和浏览服务
	 */
	public LinkSyncController(CurrentIdentityProvider currentIdentityProvider, LinkSyncService linkSyncService) {
		this.currentIdentityProvider = currentIdentityProvider;
		this.linkSyncService = linkSyncService;
	}

	/**
	 * 匹配预览或全量同步。
	 * @param id 关联类型标识
	 * @param body 写入参数
	 * @return 匹配预览、全量或增量同步结果
	 */
	@PostMapping("/{id}/sync")
	@Operation(operationId = "linkSyncSync", summary = "匹配预览、全量或增量同步")
	@RequiresPermission(value = "object:link:execute", label = "同步关联实例")
	@PermissionDependencies({ "object:link:read", "object:type:read", "object:instance:read", "dataset:definition:read",
			"dataset:definition:execute", "pipeline:flow:read", "dataconnection:data-source:read",
			"dataconnection:data-source:execute" })
	public DataResponse<LinkSyncRunVO> sync(@Parameter(description = "关联类型标识") @PathVariable String id,
			@Valid @RequestBody LinkSyncRequestVO body) {
		LinkSyncRunDTO linkSyncRun = this.linkSyncService.sync(this.currentIdentityProvider.getCurrentIdentity(), id,
				body.version(), body.runId(), body.preview(), body.retryOf(), body.cursorField());
		LinkSyncRunVO response = LinkSyncRunVO.from(linkSyncRun);
		return DataResponse.success(response);
	}

	/**
	 * 查询同步历史。
	 * @param id 关联类型标识
	 * @param page 分页参数
	 * @return 查询同步历史结果
	 */
	@GetMapping("/{id}/runs")
	@Operation(operationId = "linkSyncRuns", summary = "查询同步历史")
	@RequiresPermission(value = "object:link:read", label = "查看关联类型")
	@PermissionDependencies({ "object:type:read", "object:instance:read" })
	public PageResponse<LinkSyncRunVO> runs(@Parameter(description = "关联类型标识") @PathVariable String id,
			@Valid @ModelAttribute PageRequest page) {
		var result = this.linkSyncService.runs(this.currentIdentityProvider.getCurrentIdentity(), id, page.getPage(),
				page.getPageSize());
		return PageResponse.success(result.items().stream().map(LinkSyncRunVO::from).toList(), result.total(), page);
	}

	/**
	 * 双向查看有效或历史关联。
	 * @param typeId 限定关联类型
	 * @param outgoingOnly 是否仅查询作为来源端的记录
	 * @param objectId 限定任一端对象
	 * @param history 仅历史关联
	 * @param page 分页参数
	 * @return 双向查看有效或历史关联结果
	 */
	@GetMapping("/instances")
	@Operation(operationId = "linkSyncInstances", summary = "双向查看有效或历史关联")
	@RequiresPermission(value = "object:link:read", label = "查看关联类型")
	@PermissionDependencies({ "object:type:read", "object:instance:read" })
	public PageResponse<LinkInstanceVO> instances(
			@Parameter(description = "限定关联类型") @RequestParam(defaultValue = "") String typeId,
			@Parameter(description = "限定任一端对象") @RequestParam(defaultValue = "") String objectId,
			@Parameter(description = "仅来源端，须指定来源") @RequestParam(defaultValue = "false") boolean outgoingOnly,
			@Parameter(description = "仅历史关联") @RequestParam(defaultValue = "false") boolean history,
			@Valid @ModelAttribute PageRequest page) {
		var result = this.linkSyncService.instances(this.currentIdentityProvider.getCurrentIdentity(), typeId, objectId,
				outgoingOnly, history, page.getPage(), page.getPageSize());
		return PageResponse.success(result.items().stream().map(LinkInstanceVO::from).toList(), result.total(), page);
	}

	/**
	 * 解除指定关联。
	 * @param id 关联实例标识
	 * @param body 写入参数
	 * @return 解除指定关联结果
	 */
	@PostMapping("/instances/{id}/unlink")
	@Operation(operationId = "linkSyncUnlink", summary = "解除指定关联")
	@RequiresPermission(value = "object:link:unlink", label = "解除关联")
	@PermissionDependencies({ "object:link:read", "object:type:read", "object:instance:read" })
	public BaseResponse unlink(@Parameter(description = "关联实例标识") @PathVariable String id,
			@Valid @RequestBody ObjectTypeChangeVO body) {
		this.linkSyncService.unlink(this.currentIdentityProvider.getCurrentIdentity(), id, body.version());
		return BaseResponse.success();
	}

}
