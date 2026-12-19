package io.ontoaxis.app.controller;

import io.ontoaxis.app.integration.LineagePermissionAnalysis;
import io.ontoaxis.app.vo.LineagePermissionsVO;
import io.ontoaxis.core.security.authorization.AuthorizationService;
import io.ontoaxis.core.security.permission.RequiresPermission;
import io.ontoaxis.web.web.DataResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 只读检查当前工作流资源的访问与提交条件。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@RestController
@RequestMapping("/api/lineage")
@Tag(name = "数据血缘")
public class LineagePermissionController {

	private final AuthorizationService authorizationService;

	private final LineagePermissionAnalysis lineagePermissionAnalysis;

	/**
	 * @param authorizationService 可信入口授权
	 * @param lineagePermissionAnalysis 工作流访问诊断
	 */
	public LineagePermissionController(AuthorizationService authorizationService,
			LineagePermissionAnalysis lineagePermissionAnalysis) {
		this.authorizationService = authorizationService;
		this.lineagePermissionAnalysis = lineagePermissionAnalysis;
	}

	/**
	 * @param subject 当前身份源中的用户标识，留空表示当前登录人
	 * @param actionId 指定动作时附带提交条件分析
	 * @param objectId 本人可选的待检查对象
	 * @return 资源可见性及可选的动作诊断
	 */
	@GetMapping("/permissions")
	@Operation(operationId = "lineagePermissions", summary = "分析工作流节点权限和动作提交条件")
	@RequiresPermission(value = "lineage:graph:read", label = "查看数据血缘")
	public DataResponse<LineagePermissionsVO> permissions(
			@Parameter(description = "同身份源用户标识") @RequestParam(defaultValue = "") String subject,
			@Parameter(description = "动作标识") @RequestParam(defaultValue = "") String actionId,
			@Parameter(description = "当前用户可见的对象标识") @RequestParam(defaultValue = "") String objectId) {
		LineagePermissionsVO permissions = this.lineagePermissionAnalysis
			.inspect(this.authorizationService.currentAuthorization(), subject, actionId, objectId);
		return DataResponse.success(permissions);
	}

}
