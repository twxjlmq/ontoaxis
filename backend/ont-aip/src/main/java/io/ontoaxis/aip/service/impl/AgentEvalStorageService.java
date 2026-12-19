package io.ontoaxis.aip.service.impl;

import java.util.List;
import io.ontoaxis.aip.dto.AgentEvalCaseDTO;
import io.ontoaxis.aip.dto.AgentEvalDTO;
import io.ontoaxis.aip.dto.AgentEvalRunDTO;
import io.ontoaxis.aip.repository.impl.JooqAgentEvalRepository;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

/**
 * 在同一数据库快照读取用例和结果，写入时复核版本，不占用模型请求期间的连接。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Service
public class AgentEvalStorageService {

	private final JooqAgentEvalRepository jooqAgentEvalRepository;

	/**
	 * @param jooqAgentEvalRepository 助手评估仓储
	 */
	public AgentEvalStorageService(JooqAgentEvalRepository jooqAgentEvalRepository) {
		this.jooqAgentEvalRepository = jooqAgentEvalRepository;
	}

	/**
	 * @param actor 当前负责人
	 * @param id 助手标识
	 * @return 本人当前评估集及最近运行
	 */
	@Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
	public AgentEvalDTO loadAgentEvaluation(AuthenticatedIdentity actor, String id) {
		return this.jooqAgentEvalRepository.loadAgentEvaluation(actor, id);
	}

	/**
	 * @param actor 当前负责人
	 * @param id 助手标识
	 * @param version 预期评估集版本，零表示首次保存
	 * @param name 评估集名称
	 * @param cases 有序的固定用例
	 * @return 按预期版本保存后的评估集
	 */
	@Transactional
	public AgentEvalDTO save(AuthenticatedIdentity actor, String id, long version, String name,
			List<AgentEvalCaseDTO> cases) {
		this.jooqAgentEvalRepository.save(actor, id, version, name, cases);
		return this.jooqAgentEvalRepository.loadAgentEvaluation(actor, id);
	}

	/**
	 * @param actor 当前负责人
	 * @param id 助手标识
	 * @param run 只包含指标的运行摘要
	 * @return 与执行时测试集版本一致的最新记录
	 */
	@Transactional
	public AgentEvalDTO append(AuthenticatedIdentity actor, String id, AgentEvalRunDTO run) {
		this.jooqAgentEvalRepository.append(actor, id, run);
		return this.jooqAgentEvalRepository.loadAgentEvaluation(actor, id);
	}

}
