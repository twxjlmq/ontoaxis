package io.ontoaxis.aip.service.impl;

import io.ontoaxis.aip.dto.AgentEvalRunDTO;
import io.ontoaxis.aip.repository.impl.JooqEvalHistoryRepository;
import io.ontoaxis.core.pagination.AccessPage;
import io.ontoaxis.core.pagination.PageRequest;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

/**
 * 跨越近期结果窗口读取本人评估记录。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Service
public class EvalHistoryService {

	private final JooqEvalHistoryRepository repository;

	/**
	 * @param repository 评估运行查询
	 */
	public EvalHistoryService(JooqEvalHistoryRepository repository) {
		this.repository = repository;
	}

	/**
	 * @param actor 本人身份
	 * @param id 函数或助手标识
	 * @param logic 是否为函数
	 * @param runId 血缘指定的运行或空串
	 * @param page 页码
	 * @param size 每页大小
	 * @return 历史运行及总数
	 */
	@Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
	public AccessPage<AgentEvalRunDTO> list(AuthenticatedIdentity actor, String id, boolean logic, String runId,
			int page, int size) {
		PageRequest.validateSearch(runId, page, size);
		return this.repository.history(actor, id, logic, runId, page, size);
	}

}
