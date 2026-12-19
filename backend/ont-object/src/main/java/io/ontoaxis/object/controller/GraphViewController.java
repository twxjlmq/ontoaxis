package io.ontoaxis.object.controller;

import java.util.List;

import jakarta.validation.Valid;
import io.ontoaxis.core.security.identity.CurrentIdentityProvider;
import io.ontoaxis.core.security.permission.PermissionDependencies;
import io.ontoaxis.core.security.permission.RequiresPermission;
import io.ontoaxis.object.dto.GraphViewDTO;
import io.ontoaxis.object.service.impl.GraphViewService;
import io.ontoaxis.object.vo.GraphViewSaveVO;
import io.ontoaxis.object.vo.GraphViewVO;
import io.ontoaxis.web.web.BaseResponse;
import io.ontoaxis.web.web.DataResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 按起点维护个人关系图分析视图。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@RestController
@RequestMapping("/api/object/graph/views")
@Tag(name = "objectGraphView", description = "图分析视图")
public class GraphViewController {

	private final CurrentIdentityProvider currentIdentityProvider;

	private final GraphViewService graphViewService;

	/**
	 * @param currentIdentityProvider 当前受信身份
	 * @param graphViewService 视图管理
	 */
	public GraphViewController(CurrentIdentityProvider currentIdentityProvider, GraphViewService graphViewService) {
		this.currentIdentityProvider = currentIdentityProvider;
		this.graphViewService = graphViewService;
	}

	/**
	 * @param startId 起点对象标识
	 * @return 本人保存的视图，失效视图仅供清理
	 */
	@GetMapping
	@Operation(operationId = "objectGraphViews", summary = "查看起点对象的个人分析视图")
	@RequiresPermission(value = "object:graph:read", label = "查看关系图")
	@PermissionDependencies({ "object:link:read", "object:type:read", "object:instance:read" })
	public DataResponse<List<GraphViewVO>> list(@Parameter(description = "起点对象标识") @RequestParam String startId) {
		return DataResponse
			.success(this.graphViewService.list(this.currentIdentityProvider.getCurrentIdentity(), startId)
				.stream()
				.map(GraphViewVO::from)
				.toList());
	}

	/**
	 * @param body 个人分析条件和展示偏好
	 * @return 本次新增视图
	 */
	@PostMapping("/create")
	@Operation(operationId = "objectGraphViewCreate", summary = "保存图分析视图")
	@RequiresPermission(value = "object:graph:create", label = "保存分析视图")
	@PermissionDependencies({ "object:graph:read", "object:link:read", "object:type:read", "object:instance:read" })
	public DataResponse<GraphViewVO> create(@Valid @RequestBody GraphViewSaveVO body) {
		GraphViewDTO graphView = this.graphViewService.create(this.currentIdentityProvider.getCurrentIdentity(),
				body.name(), body.query().toDTO(), body.table());
		GraphViewVO response = GraphViewVO.from(graphView);
		return DataResponse.success(response);
	}

	/**
	 * @param id 已保存的视图标识
	 * @return 删除结果
	 */
	@PostMapping("/{id}/delete")
	@Operation(operationId = "objectGraphViewDelete", summary = "删除图分析视图")
	@RequiresPermission(value = "object:graph:delete", label = "删除分析视图")
	@PermissionDependencies({ "object:graph:read", "object:link:read", "object:type:read", "object:instance:read" })
	public BaseResponse delete(@Parameter(description = "视图标识") @PathVariable String id) {
		this.graphViewService.delete(this.currentIdentityProvider.getCurrentIdentity(), id);
		return BaseResponse.success();
	}

}
