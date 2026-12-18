package io.ontoaxis.automation.controller;

import io.ontoaxis.automation.service.ApprovalService;
import io.ontoaxis.automation.service.impl.ActionReviewerService;
import io.ontoaxis.automation.vo.AutomationApprovalVO;
import io.ontoaxis.automation.vo.ReviewDecisionVO;
import io.ontoaxis.automation.vo.ReviewerVO;
import io.ontoaxis.core.pagination.PageRequest;
import io.ontoaxis.core.security.identity.CurrentIdentityProvider;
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
 * 自动化步骤的处理人选择、个人待办与审批历史。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@RestController
@RequestMapping("/api/automation/approval")
@Tag(name = "AutomationApproval", description = "自动化顺序审批")
public class AutomationApprovalController {

	private final CurrentIdentityProvider currentIdentityProvider;

	private final ActionReviewerService actionReviewerService;

	private final ApprovalService approvalService;

	/**
	 * @param currentIdentityProvider 可信当前身份
	 * @param actionReviewerService 具有审核资格的用户
	 * @param approvalService 顺序审批服务
	 */
	public AutomationApprovalController(CurrentIdentityProvider currentIdentityProvider,
			ActionReviewerService actionReviewerService, ApprovalService approvalService) {
		this.currentIdentityProvider = currentIdentityProvider;
		this.actionReviewerService = actionReviewerService;
		this.approvalService = approvalService;
	}

	/**
	 * @param q 姓名或账号片段
	 * @return 同一身份源的可用处理人
	 */
	@GetMapping("/reviewers")
	@Operation(operationId = "automationApprovalReviewers", summary = "搜索可选审批人")
	@RequiresPermission(value = "automation:rule:read", label = "查看自动化")
	public ListResponse<ReviewerVO> reviewers(
			@Parameter(description = "用户搜索条件") @RequestParam(defaultValue = "") String q) {
		PageRequest.validateSearch(q, 1, 20);
		var actor = this.currentIdentityProvider.getCurrentIdentity();
		return ListResponse.success(this.actionReviewerService.candidates(actor, q)
			.stream()
			.map(user -> new ReviewerVO(user.subject(),
					user.displayName() == null || user.displayName().isBlank() ? user.username()
							: user.displayName() + " (" + user.username() + ")"))
			.toList());
	}

	/**
	 * @param page 分页条件
	 * @return 本人申请、待处理及已处理的审批
	 */
	@GetMapping("/list")
	@Operation(operationId = "automationApprovalList", summary = "查看自动化审批待办和历史")
	@RequiresPermission(value = "object:action:review", label = "审核动作")
	public PageResponse<AutomationApprovalVO> list(@Valid @ModelAttribute PageRequest page) {
		var result = this.approvalService.list(this.currentIdentityProvider.getCurrentIdentity(), page.getPage(),
				page.getPageSize());
		return PageResponse.success(result.items().stream().map(AutomationApprovalVO::from).toList(), result.total(),
				page);
	}

	/**
	 * @param id 审批请求标识
	 * @param decision 当前一级的处理意见
	 * @return 决定已登记，实际运行结果在历史中查看
	 */
	@PostMapping("/{id}/decide")
	@Operation(operationId = "automationApprovalDecide", summary = "处理当前一级审批")
	@RequiresPermission(value = "object:action:review", label = "审核动作")
	public BaseResponse decide(@Parameter(description = "审批请求标识") @PathVariable String id,
			@Valid @RequestBody ReviewDecisionVO decision) {
		this.approvalService.decide(this.currentIdentityProvider.getCurrentIdentity(), id, decision.approve(),
				decision.comment());
		return BaseResponse.success();
	}

}
