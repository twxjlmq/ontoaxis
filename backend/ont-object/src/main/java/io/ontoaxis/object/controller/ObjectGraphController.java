package io.ontoaxis.object.controller;

import jakarta.validation.Valid;
import io.ontoaxis.core.security.identity.CurrentIdentityProvider;
import io.ontoaxis.core.security.permission.PermissionDependencies;
import io.ontoaxis.core.security.permission.RequiresPermission;
import io.ontoaxis.object.dto.GraphProjectionDTO;
import io.ontoaxis.object.dto.GraphResultDTO;
import io.ontoaxis.object.service.impl.GraphProjectionService;
import io.ontoaxis.object.service.impl.GraphQueryService;
import io.ontoaxis.object.vo.GraphQueryVO;
import io.ontoaxis.object.vo.GraphResultVO;
import io.ontoaxis.object.vo.GraphProjectionVO;
import io.ontoaxis.web.web.DataResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 限定负责人范围的一至三跳查询及图投影管理。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@RestController
@RequestMapping("/api/object/graph")
@Tag(name = "objectGraph", description = "关系图与图投影")
public class ObjectGraphController {

	private final CurrentIdentityProvider currentIdentityProvider;

	private final GraphProjectionService graphProjectionService;

	private final GraphQueryService graphQueryService;

	/**
	 * @param currentIdentityProvider 可信会话身份
	 * @param graphProjectionService 图投影与重建
	 * @param graphQueryService 路径查询
	 */
	public ObjectGraphController(CurrentIdentityProvider currentIdentityProvider,
			GraphProjectionService graphProjectionService, GraphQueryService graphQueryService) {
		this.currentIdentityProvider = currentIdentityProvider;
		this.graphProjectionService = graphProjectionService;
		this.graphQueryService = graphQueryService;
	}

	/**
	 * @return 当前身份的图投影状态
	 */
	@GetMapping("/status")
	@Operation(operationId = "objectGraphStatus", summary = "查询图投影进度")
	@RequiresPermission(value = "object:graph:read", label = "查看关系图")
	@PermissionDependencies({ "object:link:read", "object:type:read", "object:instance:read" })
	public DataResponse<GraphProjectionVO> status() {
		GraphProjectionDTO graphProjection = graphProjectionService
			.status(currentIdentityProvider.getCurrentIdentity());
		GraphProjectionVO response = GraphProjectionVO.from(graphProjection);
		return DataResponse.success(response);
	}

	/**
	 * @return 新的重建进度，按负责人隔离
	 */
	@PostMapping("/rebuild")
	@Operation(operationId = "objectGraphRebuild", summary = "重建本人可管理的图投影")
	@RequiresPermission(value = "object:graph:execute", label = "重建图投影")
	@PermissionDependencies({ "object:graph:read", "object:link:read", "object:type:read", "object:instance:read" })
	public DataResponse<GraphProjectionVO> rebuild() {
		GraphProjectionDTO graphProjection = graphProjectionService
			.rebuild(currentIdentityProvider.getCurrentIdentity());
		GraphProjectionVO response = GraphProjectionVO.from(graphProjection);
		return DataResponse.success(response);
	}

	/**
	 * @param request 逐跳类型和方向、终点条件及分页
	 * @return 当前有效的授权路径
	 */
	@PostMapping("/paths")
	@Operation(operationId = "objectGraphPaths", summary = "按指定关联执行一至三跳路径查询")
	@RequiresPermission(value = "object:graph:read", label = "查看关系图")
	@PermissionDependencies({ "object:link:read", "object:type:read", "object:instance:read" })
	public DataResponse<GraphResultVO> paths(@Valid @RequestBody GraphQueryVO request) {
		GraphResultDTO graphResult = graphQueryService.query(currentIdentityProvider.getCurrentIdentity(),
				request.toDTO());
		GraphResultVO response = GraphResultVO.from(graphResult);
		return DataResponse.success(response);
	}

}
