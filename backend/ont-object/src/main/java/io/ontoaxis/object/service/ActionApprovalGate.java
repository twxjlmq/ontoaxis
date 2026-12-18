package io.ontoaxis.object.service;

import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.object.dto.ActionRunDTO;

/**
 * 动作命令侧的单人审核门禁。凭证绑定不可变的动作请求，不采信客户端传入的审核结果。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public interface ActionApprovalGate {

	/**
	 * 在审批决定提交后、动作写事务开始前校验原发起人的上游执行资格。
	 * @param actor 原发起人
	 * @param request 已批准的动作请求
	 */
	void requireApplicant(AuthenticatedIdentity actor, ActionRunDTO request);

	/**
	 * 事务外验证指定处理人的实时资格，未指定审核人则跳过。
	 * @param actor 申请人
	 * @param reviewer 指定审核人
	 */
	void requireReviewer(AuthenticatedIdentity actor, String reviewer);

	/**
	 * 与待审命令在同一 PostgreSQL 事务写入。
	 * @param actor 已授权发起人
	 * @param requestId 不可复用的请求标识
	 * @param reviewer 同签发者下指定的审核人
	 * @param name 提交时的动作名称
	 * @param summary 不含属性值的变更范围
	 */
	void submit(AuthenticatedIdentity actor, String requestId, String reviewer, String name, String summary);

	/**
	 * @param actor 命令绑定的原发起人
	 * @param requestId 已持久化的动作请求标识
	 * @return 服务端记录的 PENDING、APPROVED 或 REJECTED，找不到凭证时拒绝
	 */
	String decision(AuthenticatedIdentity actor, String requestId);

	/**
	 * @param actor 原申请人
	 * @param requestId 已拒绝的申请
	 * @return 原申请人可以查阅的拒绝意见
	 */
	String rejectionComment(AuthenticatedIdentity actor, String requestId);

}
