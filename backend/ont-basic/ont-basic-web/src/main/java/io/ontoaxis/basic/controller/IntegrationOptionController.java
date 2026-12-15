package io.ontoaxis.basic.controller;

import io.ontoaxis.basic.capability.DictionaryPermissions;
import io.ontoaxis.basic.capability.OperationTypePermissions;
import io.ontoaxis.basic.dto.OperationTypeDTO;
import io.ontoaxis.basic.service.DictionaryService;
import io.ontoaxis.basic.service.OperationTypeService;
import io.ontoaxis.basic.vo.IntegrationOptionVO;
import io.ontoaxis.core.security.permission.RequiresPermission;
import io.ontoaxis.web.web.ListResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 外部只读选项。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Tag(name = "integrationOption", description = "外部只读选项")
@RestController
@RequestMapping("/api/integration")
@SecurityRequirement(name = "externalBearer")
public class IntegrationOptionController {

	private final DictionaryService dictionaryService;

	private final OperationTypeService operationTypeService;

	/**
	 * 注入外部只读选项的依赖。
	 * @param dictionaryService 字典服务
	 * @param operationTypeService 操作类型服务
	 */
	public IntegrationOptionController(DictionaryService dictionaryService, OperationTypeService operationTypeService) {
		this.dictionaryService = dictionaryService;
		this.operationTypeService = operationTypeService;
	}

	/**
	 * 读取当前启用的字典项。
	 * @param id 字典标识
	 * @return 启用选项
	 */
	@Operation(operationId = "integrationDictionaryOptions", summary = "读取当前字典的启用选项。")
	@GetMapping("/dictionary/{id}/options")
	@RequiresPermission(value = DictionaryPermissions.READ, label = "查看字典")
	public ListResponse<IntegrationOptionVO> dictionary(
			@Parameter(description = "字典标识", required = true) @PathVariable String id) {
		return ListResponse.success(this.dictionaryService.findOptions(id)
			.stream()
			.map(item -> new IntegrationOptionVO(item.code(), item.name()))
			.toList());
	}

	/**
	 * 读取已启用的操作类型。
	 * @return 启用选项
	 */
	@Operation(operationId = "integrationOperationTypeOptions", summary = "读取启用的操作类型。")
	@GetMapping("/operation-type/options")
	@RequiresPermission(value = OperationTypePermissions.READ_PERMISSION, label = "查看操作类型")
	public ListResponse<IntegrationOptionVO> operationTypes() {
		return ListResponse.success(this.operationTypeService.findOperationTypeOptions()
			.stream()
			.filter(OperationTypeDTO::enabled)
			.map(item -> new IntegrationOptionVO(item.code(), item.name()))
			.toList());
	}

}
