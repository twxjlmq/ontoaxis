package io.ontoaxis.automation.service;

import java.util.List;

import io.ontoaxis.automation.dto.AutomationApprovalDTO;
import io.ontoaxis.core.pagination.AccessPage;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;

/**
 * 每次运行的独立人工审批步骤，与动作自身的审核分别校验。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public interface ApprovalService {

	/**
	 * @param actor 规则所有人
	 * @param reviewers 按顺序排列的处理人
	 */
	void validate(AuthenticatedIdentity actor, List<String> reviewers);

	/**
	 * @param actor 规则所有人
	 * @param runId 运行标识
	 * @param release 发布号
	 * @param stepKey 固定步骤编码
	 * @param stepName 审批名称
	 * @param reviewers 按顺序排列的处理人
	 * @return 首次申请或重放的步骤状态，PENDING、SUCCEEDED 或 REJECTED
	 */
	String request(AuthenticatedIdentity actor, String runId, long release, String stepKey, String stepName,
			List<String> reviewers);

	/**
	 * @param actor 当前用户
	 * @param page 当前页
	 * @param size 每页条数
	 * @return 本人的申请、待办及已办
	 */
	AccessPage<AutomationApprovalDTO> list(AuthenticatedIdentity actor, int page, int size);

	/**
	 * @param actor 当前处理人
	 * @param id 审批标识
	 * @param approve 是否通过
	 * @param comment 处理意见
	 */
	void decide(AuthenticatedIdentity actor, String id, boolean approve, String comment);

}
