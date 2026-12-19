package io.ontoaxis.basic.controller;

import jakarta.validation.Valid;

import io.ontoaxis.basic.capability.SystemParameterPermissions;
import io.ontoaxis.basic.dto.SystemParameterDTO;
import io.ontoaxis.basic.dto.WriteMetadataDTO;
import io.ontoaxis.basic.service.SystemParameterService;
import io.ontoaxis.basic.vo.SystemParameterVO;
import io.ontoaxis.basic.vo.UpdateSystemParameterVO;
import io.ontoaxis.core.security.context.AuthorizationMetadataContext;
import io.ontoaxis.core.security.permission.RequiresPermission;
import io.ontoaxis.web.web.DataResponse;
import io.ontoaxis.web.web.ListResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 系统参数管理的 HTTP 入口。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Tag(name = "parameter", description = "系统参数管理")
@RestController
@RequestMapping("/api/system/parameter")
public class SystemParameterController {

	private final SystemParameterService systemParameterService;

	private final AuthorizationMetadataContext authorizationMetadataContext;

	/**
	 * @param systemParameterService 系统参数用例
	 * @param authorizationMetadataContext 可信入口元数据
	 */
	public SystemParameterController(SystemParameterService systemParameterService,
			AuthorizationMetadataContext authorizationMetadataContext) {
		this.systemParameterService = systemParameterService;
		this.authorizationMetadataContext = authorizationMetadataContext;
	}

	/**
	 * 查看已声明的系统参数。
	 * @return 查询结果
	 */
	@Operation(operationId = "parameterList", summary = "查看已声明的系统参数")
	@GetMapping("/list")
	@RequiresPermission(value = SystemParameterPermissions.READ, label = "查看系统参数")
	public ListResponse<SystemParameterVO> list() {
		return ListResponse
			.success(this.systemParameterService.findParameters().stream().map(SystemParameterVO::fromDTO).toList());
	}

	/**
	 * 保存系统参数。
	 * @param id 系统参数标识
	 * @param command 保存系统参数的输入
	 * @return 操作结果
	 */
	@Operation(operationId = "parameterUpdate", summary = "保存系统参数")
	@PostMapping("/{id}/update")
	@RequiresPermission(value = SystemParameterPermissions.UPDATE, label = "修改系统参数")
	public DataResponse<SystemParameterVO> update(
			@Parameter(description = "参数标识", required = true) @PathVariable String id,
			@Valid @RequestBody UpdateSystemParameterVO command) {
		WriteMetadataDTO metadata = WriteMetadataDTO
			.fromAuthorization(this.authorizationMetadataContext.requireCurrent());
		SystemParameterDTO systemParameter = this.systemParameterService.update(id, command.value(), metadata);
		SystemParameterVO response = SystemParameterVO.fromDTO(systemParameter);
		return DataResponse.success(response);
	}

}
