package io.ontoaxis.basic.controller;

import jakarta.validation.Valid;

import io.ontoaxis.basic.capability.DictionaryPermissions;
import io.ontoaxis.basic.dto.DictionaryDTO;
import io.ontoaxis.basic.dto.WriteMetadataDTO;
import io.ontoaxis.basic.service.DictionaryService;
import io.ontoaxis.basic.vo.DictionaryTreeVO;
import io.ontoaxis.basic.vo.DictionaryVO;
import io.ontoaxis.basic.vo.SaveDictionaryVO;
import io.ontoaxis.core.pagination.AccessPage;
import io.ontoaxis.core.pagination.PageRequest;
import io.ontoaxis.core.security.context.AuthorizationMetadataContext;
import io.ontoaxis.core.security.permission.RequiresPermission;
import io.ontoaxis.web.web.BaseResponse;
import io.ontoaxis.web.web.DataResponse;
import io.ontoaxis.web.web.ListResponse;
import io.ontoaxis.web.web.PageResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 字典管理的 HTTP 入口。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Tag(name = "dictionary", description = "字典管理")
@RestController
@RequestMapping("/api/system/dictionary")
public class DictionaryController {

	private final DictionaryService dictionaryService;

	private final AuthorizationMetadataContext authorizationMetadataContext;

	/**
	 * @param dictionaryService 字典用例
	 * @param authorizationMetadataContext 可信入口元数据
	 */
	public DictionaryController(DictionaryService dictionaryService,
			AuthorizationMetadataContext authorizationMetadataContext) {
		this.dictionaryService = dictionaryService;
		this.authorizationMetadataContext = authorizationMetadataContext;
	}

	/**
	 * 分页查询字典。
	 * @param parentId 上级标识
	 * @param query 编码或名称片段
	 * @param pageRequest 统一分页
	 * @return 查询结果
	 */
	@Operation(operationId = "dictionaryList", summary = "分页查询字典")
	@GetMapping("/list")
	@RequiresPermission(value = DictionaryPermissions.READ, label = "查看字典")
	public PageResponse<DictionaryVO> list(
			@Parameter(description = "上级标识，留空查询根字典") @RequestParam(required = false) String parentId,
			@Parameter(description = "字典名称或编码") @RequestParam(defaultValue = "") String query,
			@Valid @ModelAttribute PageRequest pageRequest) {
		AccessPage<DictionaryDTO> result = this.dictionaryService.findDictionaries(parentId, query,
				pageRequest.getPage(), pageRequest.getPageSize());
		return PageResponse.success(result.items().stream().map(DictionaryVO::fromDTO).toList(), result.total(),
				pageRequest);
	}

	/**
	 * @param code 根字典编码
	 * @return 可选后代树
	 */
	@Operation(operationId = "dictionaryTree", summary = "按根编码获取启用的字典树")
	@GetMapping("/tree")
	@RequiresPermission(value = DictionaryPermissions.READ, label = "查看字典")
	public ListResponse<DictionaryTreeVO> tree(
			@Parameter(description = "根编码", required = true) @RequestParam String code) {
		return ListResponse.success(DictionaryTreeVO.tree(this.dictionaryService.findTree(code)));
	}

	/**
	 * @param code 根编码
	 * @param parentId 上级标识
	 * @param pageRequest 统一分页
	 * @return 可供选择的直接下级
	 */
	@Operation(operationId = "dictionaryChildren", summary = "按根编码或上级标识分页查询可选下级")
	@GetMapping("/children")
	@RequiresPermission(value = DictionaryPermissions.READ, label = "查看字典")
	public PageResponse<DictionaryVO> children(
			@Parameter(description = "根编码，与上级标识二选一") @RequestParam(required = false) String code,
			@Parameter(description = "上级标识") @RequestParam(required = false) String parentId,
			@Valid @ModelAttribute PageRequest pageRequest) {
		AccessPage<DictionaryDTO> result = this.dictionaryService.findChildren(code, parentId, pageRequest.getPage(),
				pageRequest.getPageSize());
		return PageResponse.success(result.items().stream().map(DictionaryVO::fromDTO).toList(), result.total(),
				pageRequest);
	}

	/**
	 * 查询当前启用的字典项。
	 * @param id 字典标识
	 * @return 查询结果
	 */
	@Operation(operationId = "dictionaryOptions", summary = "查询当前启用的字典项")
	@GetMapping("/{id}/options")
	@RequiresPermission(value = DictionaryPermissions.READ, label = "查看字典")
	public ListResponse<DictionaryVO> options(
			@Parameter(description = "字典标识", required = true) @PathVariable String id) {
		return ListResponse
			.success(this.dictionaryService.findOptions(id).stream().map(DictionaryVO::fromDTO).toList());
	}

	/**
	 * 新增字典节点。
	 * @param command 新增字典节点的输入
	 * @return 操作结果
	 */
	@Operation(operationId = "dictionaryCreate", summary = "新增字典节点")
	@PostMapping("/create")
	@RequiresPermission(value = DictionaryPermissions.CREATE, label = "新增字典")
	public DataResponse<DictionaryVO> create(@Valid @RequestBody SaveDictionaryVO command) {
		DictionaryDTO dictionary = this.dictionaryService.create(command.toDTO(), metadata());
		DictionaryVO response = DictionaryVO.fromDTO(dictionary);
		return DataResponse.success(response);
	}

	/**
	 * 更新字典节点。
	 * @param id 字典标识
	 * @param command 更新字典节点的输入
	 * @return 操作结果
	 */
	@Operation(operationId = "dictionaryUpdate", summary = "更新字典节点")
	@PostMapping("/{id}/update")
	@RequiresPermission(value = DictionaryPermissions.UPDATE, label = "修改字典")
	@PreAuthorize("!#command.addsChildren() or @defaultAuthorizationService.currentPermissions().contains('"
			+ DictionaryPermissions.CREATE + "')")
	public DataResponse<DictionaryVO> update(@Parameter(description = "字典标识", required = true) @PathVariable String id,
			@Valid @RequestBody SaveDictionaryVO command) {
		DictionaryDTO dictionary = this.dictionaryService.update(id, command.toDTO(), metadata());
		DictionaryVO response = DictionaryVO.fromDTO(dictionary);
		return DataResponse.success(response);
	}

	/**
	 * 删除字典。
	 * @param id 字典标识
	 * @return 操作结果
	 */
	@Operation(operationId = "dictionaryDelete", summary = "删除字典")
	@PostMapping("/{id}/delete")
	@RequiresPermission(value = DictionaryPermissions.DELETE, label = "删除字典")
	public BaseResponse delete(@Parameter(description = "字典标识", required = true) @PathVariable String id) {
		this.dictionaryService.delete(id, metadata());
		return BaseResponse.success();
	}

	/**
	 * @return 当前调用者的可信写入元数据
	 */
	private WriteMetadataDTO metadata() {
		return WriteMetadataDTO.fromAuthorization(this.authorizationMetadataContext.requireCurrent());
	}

}
