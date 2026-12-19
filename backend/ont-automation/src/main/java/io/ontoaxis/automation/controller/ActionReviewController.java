package io.ontoaxis.automation.controller;

import io.ontoaxis.automation.service.impl.ActionReviewCallbackService;
import io.ontoaxis.automation.service.impl.ActionReviewerService;
import io.ontoaxis.automation.service.impl.ActionReviewService;
import io.ontoaxis.automation.vo.ActionReviewVO;
import io.ontoaxis.automation.vo.ReviewDecisionVO;
import io.ontoaxis.automation.vo.ReviewerVO;
import io.ontoaxis.core.pagination.PageRequest;
import io.ontoaxis.core.security.identity.CurrentIdentityProvider;
import io.ontoaxis.core.security.permission.PermissionDependencies;
import io.ontoaxis.core.security.permission.RequiresPermission;
import io.ontoaxis.web.web.BaseResponse;
import io.ontoaxis.web.web.ListResponse;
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
 * 管理单人动作审核和回调重试。所有操作均从登录上下文确定参与人。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@RestController
@RequestMapping("/api/automation/action-review")
@Tag(name = "ActionReview", description = "动作审核")
public class ActionReviewController {

	private final CurrentIdentityProvider currentIdentityProvider;

	private final ActionReviewerService actionReviewerService;

	private final ActionReviewService actionReviewService;

	private final ActionReviewCallbackService actionReviewCallbackService;

	/**
	 * @param currentIdentityProvider 当前登录主体
	 * @param actionReviewerService 可选处理人
	 * @param actionReviewService 审核列表
	 * @param actionReviewCallbackService 处理决定及回调
	 */
	public ActionReviewController(CurrentIdentityProvider currentIdentityProvider,
			ActionReviewerService actionReviewerService, ActionReviewService actionReviewService,
			ActionReviewCallbackService actionReviewCallbackService) {
		this.currentIdentityProvider = currentIdentityProvider;
		this.actionReviewerService = actionReviewerService;
		this.actionReviewService = actionReviewService;
		this.actionReviewCallbackService = actionReviewCallbackService;
	}

	/**
	 * @param q 用户名或姓名片段
	 * @return 匹配且具备权限的候选人
	 */
	@GetMapping("/reviewers")
	@Operation(operationId = "actionReviewReviewers", summary = "搜索可用的动作审核人")
	@RequiresPermission(value = "object:action:read", label = "查看动作类型")
	@PermissionDependencies({ "object:type:read", "object:instance:read", "object:link:read" })
	public ListResponse<ReviewerVO> reviewers(
			@Parameter(description = "用户搜索条件") @RequestParam(defaultValue = "") String q) {
		var actor = currentIdentityProvider.getCurrentIdentity();
		return ListResponse.success(actionReviewerService.candidates(actor, q)
			.stream()
			.map(user -> new ReviewerVO(user.subject(),
					user.displayName() == null || user.displayName().isBlank() ? user.username()
							: user.displayName() + " (" + user.username() + ")"))
			.toList());
	}

	/**
	 * @param page 分页条件
	 * @return 审核待办和历史
	 */
	@GetMapping("/list")
	@Operation(operationId = "actionReviewList", summary = "查询参与的动作审核")
	@RequiresPermission(value = "object:action:review", label = "审核动作")
	public PageResponse<ActionReviewVO> list(@Valid @ModelAttribute PageRequest page) {
		var rows = actionReviewService.list(currentIdentityProvider.getCurrentIdentity(), page.getPage(),
				page.getPageSize());
		return PageResponse.success(rows.items().stream().map(ActionReviewVO::from).toList(), rows.total(), page);
	}

	/**
	 * @param id 申请标识
	 * @param decision 审核意见
	 * @return 处理结果，实际执行结论见审核记录
	 */
	@PostMapping("/{id}/decide")
	@Operation(operationId = "actionReviewDecide", summary = "审核并恢复对应动作")
	@RequiresPermission(value = "object:action:review", label = "审核动作")
	public BaseResponse decide(@Parameter(description = "申请标识") @PathVariable String id,
			@Valid @RequestBody ReviewDecisionVO decision) {
		actionReviewCallbackService.applyReviewDecision(currentIdentityProvider.getCurrentIdentity(), id,
				decision.approve(), decision.comment());
		return BaseResponse.success();
	}

}
