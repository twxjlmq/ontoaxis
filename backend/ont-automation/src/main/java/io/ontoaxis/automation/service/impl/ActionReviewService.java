package io.ontoaxis.automation.service.impl;

import io.ontoaxis.automation.dto.ActionReviewDTO;
import io.ontoaxis.automation.dto.ReviewDecisionDTO;
import io.ontoaxis.automation.repository.impl.JooqActionReviewRepository;
import io.ontoaxis.core.pagination.AccessPage;
import io.ontoaxis.core.pagination.PageRequest;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

/**
 * 将待办处理和最终业务状态登记分成短事务，审核事实不随业务冲突撤销。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Service
public class ActionReviewService {

	private final JooqActionReviewRepository jooqActionReviewRepository;

	/**
	 * @param jooqActionReviewRepository 审核记录存取
	 */
	public ActionReviewService(JooqActionReviewRepository jooqActionReviewRepository) {
		this.jooqActionReviewRepository = jooqActionReviewRepository;
	}

	/**
	 * @param actor 当前用户
	 * @param page 页码
	 * @param size 每页条数
	 * @return 当前用户参与的审核记录
	 */
	@Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
	public AccessPage<ActionReviewDTO> list(AuthenticatedIdentity actor, int page, int size) {
		PageRequest.validateSearch("", page, size);
		return jooqActionReviewRepository.list(actor, page, size);
	}

	/**
	 * @param actor 登录审核人
	 * @param id 申请标识
	 * @param approve 是否通过
	 * @param comment 审核意见
	 * @return 用于恢复命令的可信上下文
	 */
	@Transactional
	public ReviewDecisionDTO decide(AuthenticatedIdentity actor, String id, boolean approve, String comment) {
		return jooqActionReviewRepository.decide(actor, id, approve ? "APPROVED" : "REJECTED", comment.strip());
	}

	/**
	 * @param actor 登录审核人
	 * @param id 申请标识
	 * @param message 安全的执行提示
	 * @param status 动作执行结论
	 */
	@Transactional
	public void complete(AuthenticatedIdentity actor, String id, String status, String message) {
		jooqActionReviewRepository.complete(actor, id, status, message);
	}

}
