package io.ontoaxis.workshop.controller;

import java.util.List;
import jakarta.validation.Valid;
import io.ontoaxis.core.security.authorization.AuthorizationService;
import io.ontoaxis.core.security.permission.RequiresPermission;
import io.ontoaxis.core.security.permission.PermissionDependencies;
import io.ontoaxis.web.web.DataResponse;
import io.ontoaxis.web.web.BaseResponse;
import io.ontoaxis.workshop.dto.LineageViewDTO;
import io.ontoaxis.workshop.service.impl.LineageViewService;
import io.ontoaxis.workshop.vo.LineageViewVO;
import io.ontoaxis.workshop.vo.LineageViewWriteVO;
import io.ontoaxis.workshop.vo.WorkshopVersionVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

/**
 * 个人血缘布局与同身份域的只读共享。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@RestController
@RequestMapping("/api/lineage/views")
@Tag(name = "工作流血缘")
public class LineageViewController {

	private final AuthorizationService authorizationService;

	private final LineageViewService lineageViewService;

	/**
	 * @param authorizationService 当前授权
	 * @param lineageViewService 画面服务
	 */
	public LineageViewController(AuthorizationService authorizationService, LineageViewService lineageViewService) {
		this.authorizationService = authorizationService;
		this.lineageViewService = lineageViewService;
	}

	/**
	 * @param page 页码
	 * @param id 指定自己保存的视图查询版本
	 * @return 可见视图
	 */
	@GetMapping
	@Operation(operationId = "lineageViewList", summary = "查询个人、共享视图和历史修订")
	@RequiresPermission(value = "lineage:graph:read", label = "查看数据血缘")
	public DataResponse<List<LineageViewVO>> list(
			@Parameter(description = "个人视图标识") @RequestParam(defaultValue = "") String id,
			@Parameter(description = "页码，每页20条") @RequestParam(defaultValue = "1") int page) {
		return DataResponse.success(lineageViewService.list(authorizationService.currentAuthorization(), id, page)
			.stream()
			.map(LineageViewVO::from)
			.toList());
	}

	/**
	 * @param body 新增或更新
	 * @return 最新修订
	 */
	@PostMapping("/save")
	@Operation(operationId = "lineageViewSave", summary = "保存工作流视图修订")
	@RequiresPermission(value = "lineage:view:write", label = "保存及共享工作流血缘视图")
	@PermissionDependencies("lineage:graph:read")
	public DataResponse<LineageViewVO> save(@Valid @RequestBody LineageViewWriteVO body) {
		LineageViewDTO lineageView = lineageViewService.save(authorizationService.currentAuthorization(), body.id(),
				body.version(), body.title(), body.layout(), body.recipient());
		LineageViewVO response = LineageViewVO.from(lineageView);
		return DataResponse.success(response);
	}

	/**
	 * @param id 个人视图
	 * @param body 基线修订
	 * @return 删除结果
	 */
	@PostMapping("/{id}/delete")
	@Operation(operationId = "lineageViewDelete", summary = "删除个人工作流视图并取消共享")
	@RequiresPermission(value = "lineage:view:write", label = "保存及共享工作流血缘视图")
	@PermissionDependencies("lineage:graph:read")
	public BaseResponse delete(@Parameter(description = "视图标识") @PathVariable String id,
			@Valid @RequestBody WorkshopVersionVO body) {
		lineageViewService.delete(authorizationService.currentAuthorization(), id, body.version());
		return BaseResponse.success();
	}

}
