package io.ontoaxis.object.controller;

import io.ontoaxis.core.pagination.PageRequest;
import io.ontoaxis.core.security.identity.CurrentIdentityProvider;
import io.ontoaxis.core.security.permission.PermissionDependencies;
import io.ontoaxis.core.security.permission.RequiresPermission;
import io.ontoaxis.object.dto.LinkTypeDTO;
import io.ontoaxis.object.service.impl.LinkTypeService;
import io.ontoaxis.object.vo.LinkTypeVO;
import io.ontoaxis.object.vo.LinkTypeWriteVO;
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
 * 关联类型管理。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@RestController
@RequestMapping("/api/object/link")
@Tag(name = "LinkType", description = "关联类型管理")
public class LinkTypeController {

	private final CurrentIdentityProvider currentIdentityProvider;

	private final LinkTypeService linkTypeService;

	/**
	 * 使用当前可信身份访问关联资源。
	 * @param currentIdentityProvider 当前身份入口
	 * @param linkTypeService 关联类型管理服务
	 */
	public LinkTypeController(CurrentIdentityProvider currentIdentityProvider, LinkTypeService linkTypeService) {
		this.currentIdentityProvider = currentIdentityProvider;
		this.linkTypeService = linkTypeService;
	}

	/**
	 * 分页搜索关联类型。
	 * @param query 名称或 API 名称关键字
	 * @param outgoingOnly 是否仅查询作为来源端的记录
	 * @param objectTypeId 限定任一端对象类型
	 * @param page 分页参数
	 * @return 分页搜索关联类型结果
	 */
	@GetMapping("/list")
	@Operation(operationId = "linkTypeList", summary = "分页搜索关联类型")
	@RequiresPermission(value = "object:link:read", label = "查看关联类型")
	@PermissionDependencies({ "object:type:read", "object:instance:read" })
	public PageResponse<LinkTypeVO> list(
			@Parameter(description = "名称或 API 名称关键字") @RequestParam(defaultValue = "") String query,
			@Parameter(description = "限定任一端对象类型") @RequestParam(defaultValue = "") String objectTypeId,
			@Parameter(description = "仅来源端，须指定来源") @RequestParam(defaultValue = "false") boolean outgoingOnly,
			@Valid @ModelAttribute PageRequest page) {
		var result = this.linkTypeService.list(this.currentIdentityProvider.getCurrentIdentity(), query, objectTypeId,
				outgoingOnly, page.getPage(), page.getPageSize());
		return PageResponse.success(result.items().stream().map(LinkTypeVO::from).toList(), result.total(), page);
	}

	/**
	 * 查看当前或指定版本。
	 * @param id 关联类型标识
	 * @param release 指定版本，零表示当前
	 * @return 查看当前或指定版本结果
	 */
	@GetMapping("/{id}/detail")
	@Operation(operationId = "linkTypeDetail", summary = "查看当前或指定版本")
	@RequiresPermission(value = "object:link:read", label = "查看关联类型")
	@PermissionDependencies({ "object:type:read", "object:instance:read" })
	public DataResponse<LinkTypeVO> detail(@Parameter(description = "关联类型标识") @PathVariable String id,
			@Parameter(description = "指定版本，零表示当前") @RequestParam(defaultValue = "0") long release) {
		LinkTypeDTO linkType = this.linkTypeService.detail(this.currentIdentityProvider.getCurrentIdentity(), id,
				release);
		LinkTypeVO response = LinkTypeVO.from(linkType);
		return DataResponse.success(response);
	}

	/**
	 * 创建关联类型。
	 * @param body 写入参数
	 * @return 创建关联类型结果
	 */
	@PostMapping("/create")
	@Operation(operationId = "linkTypeCreate", summary = "创建关联类型")
	@RequiresPermission(value = "object:link:create", label = "创建关联类型")
	@PermissionDependencies({ "object:link:read", "object:type:read", "object:instance:read",
			"dataset:definition:read" })
	public DataResponse<LinkTypeVO> create(@Valid @RequestBody LinkTypeWriteVO body) {
		LinkTypeDTO linkType = this.linkTypeService.save(this.currentIdentityProvider.getCurrentIdentity(), null,
				body.version(), body.definition().toDTO());
		LinkTypeVO response = LinkTypeVO.from(linkType);
		return DataResponse.success(response);
	}

	/**
	 * 修改关联类型。
	 * @param id 关联类型标识
	 * @param body 写入参数
	 * @return 修改关联类型结果
	 */
	@PostMapping("/{id}/update")
	@Operation(operationId = "linkTypeUpdate", summary = "修改关联类型")
	@RequiresPermission(value = "object:link:update", label = "修改关联类型")
	@PermissionDependencies({ "object:link:read", "object:type:read", "object:instance:read",
			"dataset:definition:read" })
	public DataResponse<LinkTypeVO> update(@Parameter(description = "关联类型标识") @PathVariable String id,
			@Valid @RequestBody LinkTypeWriteVO body) {
		LinkTypeDTO linkType = this.linkTypeService.save(this.currentIdentityProvider.getCurrentIdentity(), id,
				body.version(), body.definition().toDTO());
		LinkTypeVO response = LinkTypeVO.from(linkType);
		return DataResponse.success(response);
	}

	/**
	 * 移除未使用的关联类型。
	 * @param id 关联类型标识
	 * @param body 写入参数
	 * @return 移除未使用的关联类型结果
	 */
	@PostMapping("/{id}/delete")
	@Operation(operationId = "linkTypeDelete", summary = "移除未使用的关联类型")
	@RequiresPermission(value = "object:link:delete", label = "删除关联类型")
	@PermissionDependencies({ "object:link:read", "object:type:read", "object:instance:read" })
	public BaseResponse delete(@Parameter(description = "关联类型标识") @PathVariable String id,
			@Valid @RequestBody ObjectTypeChangeVO body) {
		this.linkTypeService.delete(this.currentIdentityProvider.getCurrentIdentity(), id, body.version());
		return BaseResponse.success();
	}

}
