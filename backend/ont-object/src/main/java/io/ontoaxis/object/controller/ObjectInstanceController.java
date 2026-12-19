package io.ontoaxis.object.controller;

import java.util.List;
import jakarta.validation.Valid;
import io.ontoaxis.object.dto.ObjectDetailDTO;
import io.ontoaxis.object.dto.ObjectExplorerSchemaDTO;
import io.ontoaxis.object.enums.ObjectAggregateOperator;
import io.ontoaxis.object.vo.ObjectAggregateVO;
import io.ontoaxis.object.vo.ObjectBucketVO;
import io.ontoaxis.core.pagination.PageRequest;
import io.ontoaxis.core.security.identity.CurrentIdentityProvider;
import io.ontoaxis.core.security.permission.PermissionDependencies;
import io.ontoaxis.core.security.permission.RequiresPermission;
import io.ontoaxis.object.service.impl.ObjectExplorerService;
import io.ontoaxis.object.vo.ObjectDetailVO;
import io.ontoaxis.object.vo.ObjectInstanceVO;
import io.ontoaxis.object.vo.ObjectQueryVO;
import io.ontoaxis.object.vo.ObjectExplorerSchemaVO;
import io.ontoaxis.object.vo.ObjectTypeSummaryVO;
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
 * 按当前负责人的对象类型浏览实例与来源。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@RestController
@RequestMapping("/api/object/instance")
@Tag(name = "objectInstance", description = "对象浏览器")
public class ObjectInstanceController {

	private final CurrentIdentityProvider currentIdentityProvider;

	private final ObjectExplorerService objectExplorerService;

	/**
	 * 身份只能由可信入口提供。
	 * @param currentIdentityProvider 当前会话身份提供器
	 * @param objectExplorerService 对象查询服务
	 */
	public ObjectInstanceController(CurrentIdentityProvider currentIdentityProvider,
			ObjectExplorerService objectExplorerService) {
		this.currentIdentityProvider = currentIdentityProvider;
		this.objectExplorerService = objectExplorerService;
	}

	/**
	 * 对象浏览器类型列表。
	 * @param keyword 类型名或 API 名称关键字
	 * @param page 分页参数，页码从一开始
	 * @return 当前负责人可见的类型页
	 */
	@GetMapping("/types")
	@Operation(operationId = "objectExplorerTypes", summary = "搜索可浏览对象类型")
	@RequiresPermission(value = "object:instance:read", label = "查看对象实例")
	@PermissionDependencies({ "object:type:read" })
	public PageResponse<ObjectTypeSummaryVO> types(
			@Parameter(description = "类型名称或 API 名称") @RequestParam(defaultValue = "") String keyword,
			@Valid @ModelAttribute PageRequest page) {
		var result = objectExplorerService.types(currentIdentityProvider.getCurrentIdentity(), keyword, page.getPage(),
				page.getPageSize());
		return PageResponse.success(result.items().stream().map(ObjectTypeSummaryVO::from).toList(), result.total(),
				page);
	}

	/**
	 * @param typeId 类型标识
	 * @param release 类型版本，零为当前版本
	 * @return 可浏览字段与查询权限
	 */
	@GetMapping("/{typeId}/schema")
	@Operation(operationId = "objectInstanceSchema", summary = "读取可浏览的对象类型和属性")
	@RequiresPermission(value = "object:instance:read", label = "查看对象实例")
	@PermissionDependencies({ "object:type:read" })
	public DataResponse<ObjectExplorerSchemaVO> schema(@Parameter(description = "类型标识") @PathVariable String typeId,
			@Parameter(description = "类型版本，零为当前版本") @RequestParam(defaultValue = "0") long release) {
		ObjectExplorerSchemaDTO objectExplorerSchema = objectExplorerService
			.schema(currentIdentityProvider.getCurrentIdentity(), typeId, release);
		ObjectExplorerSchemaVO response = ObjectExplorerSchemaVO.from(objectExplorerSchema);
		return DataResponse.success(response);
	}

	/**
	 * 组合筛选与排序。
	 * @param typeId 对象类型标识
	 * @param request 经入口校验的请求
	 * @return 满足全部条件的对象及总量
	 */
	@PostMapping("/{typeId}/query")
	@Operation(operationId = "objectInstanceQuery", summary = "按属性筛选对象实例")
	@RequiresPermission(value = "object:instance:read", label = "查看对象实例")
	@PermissionDependencies({ "object:type:read" })
	public PageResponse<ObjectInstanceVO> query(@Parameter(description = "类型标识") @PathVariable String typeId,
			@Valid @RequestBody ObjectQueryVO request) {
		var result = objectExplorerService.query(currentIdentityProvider.getCurrentIdentity(), typeId, request.toDTO());
		var page = new PageRequest();
		page.setPage(request.page());
		page.setPageSize(request.pageSize());
		return PageResponse.success(result.items().stream().map(ObjectInstanceVO::from).toList(), result.total(), page);
	}

	/**
	 * @param typeId 已授权的对象类型
	 * @param request 集合筛选和统计配置
	 * @return 分页前的完整分组结果
	 */
	@PostMapping("/{typeId}/aggregate")
	@Operation(operationId = "objectInstanceAggregate", summary = "按可见属性统计对象集合")
	@RequiresPermission(value = "object:instance:read", label = "查看对象实例")
	@PermissionDependencies({ "object:type:read" })
	public DataResponse<List<ObjectBucketVO>> aggregate(@Parameter(description = "类型标识") @PathVariable String typeId,
			@Valid @RequestBody ObjectAggregateVO request) {
		var result = objectExplorerService.aggregate(currentIdentityProvider.getCurrentIdentity(), typeId,
				request.query().toDTO(), request.dimensions(), ObjectAggregateOperator.valueOf(request.operator()),
				request.measure());
		return DataResponse.success(result.stream().map(ObjectBucketVO::from).toList());
	}

	/**
	 * 指定实例的属性、字段来源和历史。
	 * @param typeId 对象类型标识
	 * @param id 资源的内部标识
	 * @return 实例及写入时的来源和变更记录
	 */
	@GetMapping("/{typeId}/{id}/detail")
	@Operation(operationId = "objectInstanceDetail", summary = "查看对象实例")
	@RequiresPermission(value = "object:instance:read", label = "查看对象实例")
	@PermissionDependencies({ "object:type:read" })
	public DataResponse<ObjectDetailVO> detail(@Parameter(description = "类型标识") @PathVariable String typeId,
			@Parameter(description = "实例标识") @PathVariable String id) {
		ObjectDetailDTO objectDetail = objectExplorerService.detail(currentIdentityProvider.getCurrentIdentity(),
				typeId, id);
		ObjectDetailVO response = ObjectDetailVO.from(objectDetail);
		return DataResponse.success(response);
	}

}
