package io.ontoaxis.dataconnection.controller;

import io.ontoaxis.core.pagination.PageRequest;
import io.ontoaxis.core.security.identity.CurrentIdentityProvider;
import io.ontoaxis.core.security.permission.RequiresPermission;
import io.ontoaxis.dataconnection.dto.ApiEndpointDTO;
import io.ontoaxis.dataconnection.dto.ApiEndpointResultDTO;
import io.ontoaxis.dataconnection.service.impl.ApiEndpointFetchService;
import io.ontoaxis.dataconnection.service.impl.ApiEndpointService;
import io.ontoaxis.dataconnection.vo.ApiEndpointActionVO;
import io.ontoaxis.dataconnection.vo.ApiEndpointResultVO;
import io.ontoaxis.dataconnection.vo.ApiEndpointVO;
import io.ontoaxis.dataconnection.vo.SaveApiEndpointVO;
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
 * REST 来源下的接口配置、实时预览与采集。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@RestController
@Tag(name = "apiEndpoint", description = "接口管理")
@RequestMapping("/api/dataconnection/data-source/{sourceId}/endpoints")
public class ApiEndpointController {

	private final CurrentIdentityProvider currentIdentityProvider;

	private final ApiEndpointService apiEndpointService;

	private final ApiEndpointFetchService apiEndpointFetchService;

	/**
	 * 注入当前身份和接口服务。
	 * @param currentIdentityProvider 可信登录身份
	 * @param apiEndpointService 接口与存储服务
	 * @param apiEndpointFetchService 调用服务
	 */
	public ApiEndpointController(CurrentIdentityProvider currentIdentityProvider, ApiEndpointService apiEndpointService,
			ApiEndpointFetchService apiEndpointFetchService) {
		this.currentIdentityProvider = currentIdentityProvider;
		this.apiEndpointService = apiEndpointService;
		this.apiEndpointFetchService = apiEndpointFetchService;
	}

	/**
	 * 查询来源下的接口。
	 * @param sourceId 数据源标识
	 * @param query 名称或路径
	 * @param page 分页条件
	 * @return 接口定义和最近一次同步摘要，不含同步正文
	 */
	@GetMapping("/list")
	@Operation(operationId = "apiEndpointList", summary = "查询来源下的接口")
	@RequiresPermission(value = "dataconnection:data-source:read", label = "查看数据源")
	public PageResponse<ApiEndpointVO> list(@Parameter(description = "数据源标识") @PathVariable String sourceId,
			@Parameter(description = "名称或路径") @RequestParam(defaultValue = "") String query,
			@Valid @ModelAttribute PageRequest page) {
		PageRequest.validateSearch(query, page.getPage(), page.getPageSize());
		var result = apiEndpointService.list(currentIdentityProvider.getCurrentIdentity(), sourceId, query,
				page.getPage(), page.getPageSize());
		return PageResponse.success(result.items().stream().map(ApiEndpointVO::fromDTO).toList(), result.total(), page);
	}

	/**
	 * 新增接口。
	 * @param sourceId 数据源标识
	 * @param body 接口配置和版本
	 * @return 已保存的接口和初始版本
	 */
	@PostMapping("/create")
	@Operation(operationId = "apiEndpointCreate", summary = "新增接口")
	@RequiresPermission(value = "dataconnection:data-source:update", label = "修改或启停数据源")
	public DataResponse<ApiEndpointVO> create(@Parameter(description = "数据源标识") @PathVariable String sourceId,
			@Valid @RequestBody SaveApiEndpointVO body) {
		ApiEndpointDTO apiEndpoint = apiEndpointService.save(currentIdentityProvider.getCurrentIdentity(), sourceId,
				null, body.toDTO());
		ApiEndpointVO response = ApiEndpointVO.fromDTO(apiEndpoint);
		return DataResponse.success(response);
	}

	/**
	 * 修改接口。
	 * @param sourceId 数据源标识
	 * @param id 接口标识
	 * @param body 接口配置和版本
	 * @return 修改后的配置和版本
	 */
	@PostMapping("/{id}/update")
	@Operation(operationId = "apiEndpointUpdate", summary = "修改接口")
	@RequiresPermission(value = "dataconnection:data-source:update", label = "修改或启停数据源")
	public DataResponse<ApiEndpointVO> update(@Parameter(description = "数据源标识") @PathVariable String sourceId,
			@Parameter(description = "接口标识") @PathVariable String id, @Valid @RequestBody SaveApiEndpointVO body) {
		ApiEndpointDTO apiEndpoint = apiEndpointService.save(currentIdentityProvider.getCurrentIdentity(), sourceId, id,
				body.toDTO());
		ApiEndpointVO response = ApiEndpointVO.fromDTO(apiEndpoint);
		return DataResponse.success(response);
	}

	/**
	 * 启停接口。
	 * @param sourceId 数据源标识
	 * @param id 接口标识
	 * @param body 操作版本及确认
	 * @return 切换后的状态和版本
	 */
	@PostMapping("/{id}/switch")
	@Operation(operationId = "apiEndpointSwitch", summary = "启停接口")
	@RequiresPermission(value = "dataconnection:data-source:update", label = "修改或启停数据源")
	public DataResponse<ApiEndpointVO> toggle(@Parameter(description = "数据源标识") @PathVariable String sourceId,
			@Parameter(description = "接口标识") @PathVariable String id, @Valid @RequestBody ApiEndpointActionVO body) {
		ApiEndpointDTO apiEndpoint = apiEndpointService.toggle(currentIdentityProvider.getCurrentIdentity(), sourceId,
				body.sourceVersion(), id, body.version());
		ApiEndpointVO response = ApiEndpointVO.fromDTO(apiEndpoint);
		return DataResponse.success(response);
	}

	/**
	 * 删除接口和提取结果。
	 * @param sourceId 数据源标识
	 * @param id 接口标识
	 * @param body 操作版本及确认
	 * @return 删除状态
	 */
	@PostMapping("/{id}/delete")
	@Operation(operationId = "apiEndpointDelete", summary = "删除接口和提取结果")
	@RequiresPermission(value = "dataconnection:data-source:delete", label = "删除接口或原始表登记")
	public BaseResponse delete(@Parameter(description = "数据源标识") @PathVariable String sourceId,
			@Parameter(description = "接口标识") @PathVariable String id, @Valid @RequestBody ApiEndpointActionVO body) {
		apiEndpointService.delete(currentIdentityProvider.getCurrentIdentity(), sourceId, body.sourceVersion(), id,
				body.version());
		return BaseResponse.success();
	}

	/**
	 * 预览接口请求和映射结果。
	 * @param sourceId 数据源标识
	 * @param id 接口标识
	 * @param body 操作版本及确认
	 * @return 实时 JSON 和映射后的记录，不写入快照
	 */
	@PostMapping("/{id}/preview")
	@Operation(operationId = "apiEndpointPreview", summary = "预览接口请求和映射结果")
	@RequiresPermission(value = "dataconnection:data-source:execute", label = "预览与同步来源数据")
	public DataResponse<ApiEndpointResultVO> preview(@Parameter(description = "数据源标识") @PathVariable String sourceId,
			@Parameter(description = "接口标识") @PathVariable String id, @Valid @RequestBody ApiEndpointActionVO body) {
		ApiEndpointResultDTO apiEndpointResult = apiEndpointFetchService.execute(
				currentIdentityProvider.getCurrentIdentity(), sourceId, body.sourceVersion(), id, body.version(),
				body.confirmPost(), false);
		ApiEndpointResultVO response = ApiEndpointResultVO.fromDTO(apiEndpointResult);
		return DataResponse.success(response);
	}

	/**
	 * 同步接口提取结果。
	 * @param sourceId 数据源标识
	 * @param id 接口标识
	 * @param body 操作版本及确认
	 * @return 本次同步的记录和保存时间
	 */
	@PostMapping("/{id}/sync")
	@Operation(operationId = "apiEndpointSync", summary = "同步接口提取结果")
	@RequiresPermission(value = "dataconnection:data-source:execute", label = "预览与同步来源数据")
	public DataResponse<ApiEndpointResultVO> sync(@Parameter(description = "数据源标识") @PathVariable String sourceId,
			@Parameter(description = "接口标识") @PathVariable String id, @Valid @RequestBody ApiEndpointActionVO body) {
		ApiEndpointResultDTO apiEndpointResult = apiEndpointFetchService.execute(
				currentIdentityProvider.getCurrentIdentity(), sourceId, body.sourceVersion(), id, body.version(),
				body.confirmPost(), true);
		ApiEndpointResultVO response = ApiEndpointResultVO.fromDTO(apiEndpointResult);
		return DataResponse.success(response);
	}

	/**
	 * 查看最近同步结果。
	 * @param sourceId 数据源标识
	 * @param id 接口标识
	 * @return 当前来源版本对应的最近快照
	 */
	@GetMapping("/{id}/snapshot")
	@Operation(operationId = "apiEndpointSnapshot", summary = "查看最近同步结果")
	@RequiresPermission(value = "dataconnection:data-source:execute", label = "预览与同步来源数据")
	public DataResponse<ApiEndpointResultVO> snapshot(@Parameter(description = "数据源标识") @PathVariable String sourceId,
			@Parameter(description = "接口标识") @PathVariable String id) {
		ApiEndpointResultDTO apiEndpointResult = apiEndpointService
			.snapshot(currentIdentityProvider.getCurrentIdentity(), sourceId, id);
		ApiEndpointResultVO response = ApiEndpointResultVO.fromDTO(apiEndpointResult);
		return DataResponse.success(response);
	}

}
