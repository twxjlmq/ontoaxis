package io.ontoaxis.aip.service.impl;

import java.util.List;
import io.ontoaxis.aip.dto.AiLogicEvalCaseDTO;
import io.ontoaxis.aip.dto.AiLogicEvalDTO;
import io.ontoaxis.aip.dto.AgentEvalRunDTO;
import io.ontoaxis.aip.repository.impl.JooqAiLogicEvalRepository;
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
public class AiLogicEvalStorageService {

	private final JooqAiLogicEvalRepository jooqAiLogicEvalRepository;

	/**
	 * @param jooqAiLogicEvalRepository AI 函数评估仓储
	 */
	public AiLogicEvalStorageService(JooqAiLogicEvalRepository jooqAiLogicEvalRepository) {
		this.jooqAiLogicEvalRepository = jooqAiLogicEvalRepository;
	}

	/**
	 * @param actor 当前负责人
	 * @param id AI 函数标识
	 * @return 本人当前评估集及最近运行
	 */
	@Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
	public AiLogicEvalDTO loadLogicEvaluation(AuthenticatedIdentity actor, String id) {
		return this.jooqAiLogicEvalRepository.loadLogicEvaluation(actor, id);
	}

	/**
	 * @param actor 当前负责人
	 * @param id AI 函数标识
	 * @param version 预期评估集版本，零表示首次保存
	 * @param release 设定用例时的发布版
	 * @param name 评估集名称
	 * @param cases 有序的固定用例
	 * @return 按预期版本保存后的评估集
	 */
	@Transactional
	public AiLogicEvalDTO save(AuthenticatedIdentity actor, String id, long version, long release, String name,
			List<AiLogicEvalCaseDTO> cases) {
		this.jooqAiLogicEvalRepository.save(actor, id, version, release, name, cases);
		return this.jooqAiLogicEvalRepository.loadLogicEvaluation(actor, id);
	}

	/**
	 * @param actor 当前负责人
	 * @param id AI 函数标识
	 * @param run 只包含指标的运行摘要
	 * @return 与执行时测试集版本一致的最新记录
	 */
	@Transactional
	public AiLogicEvalDTO append(AuthenticatedIdentity actor, String id, AgentEvalRunDTO run) {
		this.jooqAiLogicEvalRepository.append(actor, id, run);
		return this.jooqAiLogicEvalRepository.loadLogicEvaluation(actor, id);
	}

}
