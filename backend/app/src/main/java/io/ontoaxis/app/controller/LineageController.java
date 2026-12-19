package io.ontoaxis.app.controller;

import io.ontoaxis.app.integration.WorkflowLineage;
import io.ontoaxis.app.vo.LineageGraphVO;
import io.ontoaxis.core.security.authorization.AuthorizationService;
import io.ontoaxis.core.security.permission.RequiresPermission;
import io.ontoaxis.web.web.DataResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 跨模块依赖浏览入口。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@RestController
@RequestMapping("/api/lineage")
@Tag(name = "数据血缘")
public class LineageController {

	private final AuthorizationService authorizationService;

	private final WorkflowLineage workflowLineage;

	/**
	 * @param authorizationService 当前有效授权
	 * @param workflowLineage 依赖事实汇总
	 */
	public LineageController(AuthorizationService authorizationService, WorkflowLineage workflowLineage) {
		this.authorizationService = authorizationService;
		this.workflowLineage = workflowLineage;
	}

	/**
	 * @return 当前用户可访问的血缘图
	 */
	@GetMapping("/graph")
	@Operation(operationId = "lineageGraph", summary = "查看资源血缘和下游影响")
	@RequiresPermission(value = "lineage:graph:read", label = "查看数据血缘")
	public DataResponse<LineageGraphVO> graph() {
		return DataResponse.success(this.workflowLineage.graph(this.authorizationService.currentAuthorization()));
	}

}
