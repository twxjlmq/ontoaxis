package io.ontoaxis.workshop.controller;

import java.util.List;
import jakarta.validation.Valid;
import io.ontoaxis.core.security.authorization.AuthorizationService;
import io.ontoaxis.core.security.permission.RequiresPermission;
import io.ontoaxis.web.web.DataResponse;
import io.ontoaxis.workshop.dto.LineageBranchDTO;
import io.ontoaxis.workshop.service.impl.LineageBranchService;
import io.ontoaxis.workshop.vo.LineageBranchVO;
import io.ontoaxis.workshop.vo.LineageBranchWriteVO;
import io.ontoaxis.workshop.vo.LineageBranchTransitionVO;
import io.ontoaxis.workshop.vo.LineageBranchCandidateVO;
import io.ontoaxis.workshop.vo.LineageBranchChangeVO;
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
 * 按本人工作稿维护函数版本变更提案。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@RestController
@RequestMapping("/api/lineage/branches")
@Tag(name = "工作流血缘")
public class LineageBranchController {

	private final AuthorizationService authorizationService;

	private final LineageBranchService lineageBranchService;

	/**
	 * @param authorizationService 当前访问授权
	 * @param lineageBranchService 分支与提案维护
	 */
	public LineageBranchController(AuthorizationService authorizationService,
			LineageBranchService lineageBranchService) {
		this.authorizationService = authorizationService;
		this.lineageBranchService = lineageBranchService;
	}

	/**
	 * @param page 页码
	 * @return 当前用户可访问的分支
	 */
	@GetMapping
	@Operation(operationId = "lineageBranchList", summary = "查询我的工作流分支")
	@RequiresPermission(value = "lineage:graph:read", label = "查看数据血缘")
	public DataResponse<List<LineageBranchVO>> list(
			@Parameter(description = "页码，每页 20 条") @RequestParam(defaultValue = "1") int page) {
		return DataResponse.success(lineageBranchService.list(authorizationService.currentAuthorization(), page)
			.stream()
			.map(LineageBranchVO::from)
			.toList());
	}

	/**
	 * @param kind 资源类型
	 * @param resourceId 工作稿标识
	 * @return 包含兼容性检查结果的升级选项
	 */
	@GetMapping("/candidates")
	@Operation(operationId = "lineageBranchCandidates", summary = "核对工作稿的函数引用和最新发布签名")
	@RequiresPermission(value = "lineage:graph:read", label = "查看数据血缘")
	public DataResponse<List<LineageBranchCandidateVO>> candidates(
			@Parameter(description = "WORKSHOP 或 AUTOMATION") @RequestParam String kind,
			@Parameter(description = "工作稿标识") @RequestParam String resourceId) {
		return DataResponse
			.success(lineageBranchService.candidates(authorizationService.currentAuthorization(), kind, resourceId)
				.stream()
				.map(LineageBranchCandidateVO::from)
				.toList());
	}

	/**
	 * @param body 分支与引用变更
	 * @return 已核验的分支
	 */
	@PostMapping("/save")
	@Operation(operationId = "lineageBranchSave", summary = "新建或更新工作流分支")
	@RequiresPermission(value = "lineage:graph:read", label = "查看数据血缘")
	public DataResponse<LineageBranchVO> save(@Valid @RequestBody LineageBranchWriteVO body) {
		LineageBranchDTO lineageBranch = lineageBranchService.save(authorizationService.currentAuthorization(),
				body.id(), body.version(), body.name(),
				body.changes().stream().map(LineageBranchChangeVO::toDTO).toList());
		LineageBranchVO response = LineageBranchVO.from(lineageBranch);
		return DataResponse.success(response);
	}

	/**
	 * @param id 分支标识
	 * @param body 分支基线和操作
	 * @return 变更后的分支
	 */
	@PostMapping("/{id}/transition")
	@Operation(operationId = "lineageBranchTransition", summary = "提交、撤回、放弃提案或合并到工作稿")
	@RequiresPermission(value = "lineage:graph:read", label = "查看数据血缘")
	public DataResponse<LineageBranchVO> transition(@Parameter(description = "分支标识") @PathVariable String id,
			@Valid @RequestBody LineageBranchTransitionVO body) {
		LineageBranchDTO lineageBranch = lineageBranchService.transition(authorizationService.currentAuthorization(),
				id, body.version(), body.operation());
		LineageBranchVO response = LineageBranchVO.from(lineageBranch);
		return DataResponse.success(response);
	}

}
