package io.ontoaxis.basic.controller;

import jakarta.validation.Valid;

import io.ontoaxis.basic.capability.DictionaryPermissions;
import io.ontoaxis.basic.dto.DictionaryDTO;
import io.ontoaxis.basic.dto.WriteMetadataDTO;
import io.ontoaxis.basic.service.DictionaryService;
import io.ontoaxis.basic.service.SystemParameterService;
import io.ontoaxis.basic.vo.DictionaryItemVO;
import io.ontoaxis.basic.vo.DictionaryVO;
import io.ontoaxis.basic.vo.DictionaryVersionVO;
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

	private final SystemParameterService systemParameterService;

	private final AuthorizationMetadataContext authorizationMetadataContext;

	/**
	 * @param dictionaryService 字典用例
	 * @param systemParameterService 编辑选项的容量限制
	 * @param authorizationMetadataContext 可信入口元数据
	 */
	public DictionaryController(DictionaryService dictionaryService, SystemParameterService systemParameterService,
			AuthorizationMetadataContext authorizationMetadataContext) {
		this.dictionaryService = dictionaryService;
		this.systemParameterService = systemParameterService;
		this.authorizationMetadataContext = authorizationMetadataContext;
	}

	/**
	 * 向具备字典查看权限的用户提供选项数量上限。
	 * @return 单个字典允许的选项数
	 */
	@Operation(operationId = "dictionaryItemLimit", summary = "读取字典项数量上限")
	@GetMapping("/item-limit")
	@RequiresPermission(value = DictionaryPermissions.READ, label = "查看字典")
	public DataResponse<Integer> getItemLimit() {
		return DataResponse.success(this.systemParameterService.getDictionaryItemLimit());
	}

	/**
	 * 分页查询字典。
	 * @param query 编码或名称片段
	 * @param pageRequest 统一分页
	 * @return 查询结果
	 */
	@Operation(operationId = "dictionaryList", summary = "分页查询字典")
	@GetMapping("/list")
	@RequiresPermission(value = DictionaryPermissions.READ, label = "查看字典")
	public PageResponse<DictionaryVO> list(
			@Parameter(description = "字典名称或编码") @RequestParam(defaultValue = "") String query,
			@Valid @ModelAttribute PageRequest pageRequest) {
		AccessPage<DictionaryDTO> result = this.dictionaryService.findDictionaries(query, pageRequest.getPage(),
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
	public ListResponse<DictionaryItemVO> options(
			@Parameter(description = "字典标识", required = true) @PathVariable String id) {
		return ListResponse
			.success(this.dictionaryService.findOptions(id).stream().map(DictionaryItemVO::fromDTO).toList());
	}

	/**
	 * 查看字典的发布历史。
	 * @param id 字典标识
	 * @param pageRequest 统一分页
	 * @return 查询结果
	 */
	@Operation(operationId = "dictionaryReleases", summary = "查看字典的发布历史")
	@GetMapping("/{id}/releases")
	@RequiresPermission(value = DictionaryPermissions.READ, label = "查看字典")
	public PageResponse<DictionaryVO> releases(
			@Parameter(description = "字典标识", required = true) @PathVariable String id,
			@Valid @ModelAttribute PageRequest pageRequest) {
		AccessPage<DictionaryDTO> result = this.dictionaryService.findReleases(id, pageRequest.getPage(),
				pageRequest.getPageSize());
		return PageResponse.success(result.items().stream().map(DictionaryVO::fromDTO).toList(), result.total(),
				pageRequest);
	}

	/**
	 * 新增字典与选项。
	 * @param command 新增字典与选项的输入
	 * @return 操作结果
	 */
	@Operation(operationId = "dictionaryCreate", summary = "新增字典与选项")
	@PostMapping("/create")
	@RequiresPermission(value = DictionaryPermissions.CREATE, label = "新增字典")
	public DataResponse<DictionaryVO> create(@Valid @RequestBody SaveDictionaryVO command) {
		return DataResponse.success(DictionaryVO.fromDTO(this.dictionaryService.create(command.toDTO(), metadata())));
	}

	/**
	 * 按版本更新字典与选项。
	 * @param id 字典标识
	 * @param command 按版本更新字典与选项的输入
	 * @return 操作结果
	 */
	@Operation(operationId = "dictionaryUpdate", summary = "按版本更新字典与选项")
	@PostMapping("/{id}/update")
	@RequiresPermission(value = DictionaryPermissions.UPDATE, label = "修改字典")
	public DataResponse<DictionaryVO> update(@Parameter(description = "字典标识", required = true) @PathVariable String id,
			@Valid @RequestBody SaveDictionaryVO command) {
		return DataResponse
			.success(DictionaryVO.fromDTO(this.dictionaryService.update(id, command.toDTO(), metadata())));
	}

	/**
	 * 发布不可变计算版本。
	 * @param id 字典标识
	 * @param command 发布不可变计算版本的输入
	 * @return 操作结果
	 */
	@Operation(operationId = "dictionaryPublish", summary = "发布不可变计算版本")
	@PostMapping("/{id}/publish")
	@RequiresPermission(value = DictionaryPermissions.PUBLISH, label = "发布字典")
	public DataResponse<DictionaryVO> publish(@Parameter(description = "字典标识", required = true) @PathVariable String id,
			@Valid @RequestBody DictionaryVersionVO command) {
		return DataResponse
			.success(DictionaryVO.fromDTO(this.dictionaryService.publish(id, command.version(), metadata())));
	}

	/**
	 * 按版本删除未发布的字典。
	 * @param id 字典标识
	 * @param command 确认删除的版本
	 * @return 操作结果
	 */
	@Operation(operationId = "dictionaryDelete", summary = "删除未发布的字典")
	@PostMapping("/{id}/delete")
	@RequiresPermission(value = DictionaryPermissions.DELETE, label = "删除字典")
	public BaseResponse delete(@Parameter(description = "字典标识", required = true) @PathVariable String id,
			@Valid @RequestBody DictionaryVersionVO command) {
		this.dictionaryService.delete(id, command.version(), metadata());
		return BaseResponse.success();
	}

	/**
	 * @return 当前调用者的可信写入元数据
	 */
	private WriteMetadataDTO metadata() {
		return WriteMetadataDTO.fromAuthorization(this.authorizationMetadataContext.requireCurrent());
	}

}
