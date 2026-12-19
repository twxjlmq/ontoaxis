package io.ontoaxis.aip.service.impl;

import java.util.List;

import io.ontoaxis.aip.dto.AgentSpanDTO;
import io.ontoaxis.aip.dto.AgentTraceDTO;
import io.ontoaxis.aip.dto.AiLogicRunSummaryDTO;
import io.ontoaxis.aip.repository.impl.JooqAiLogicRunRepository;
import io.ontoaxis.core.pagination.AccessPage;
import io.ontoaxis.core.pagination.PageRequest;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.core.util.SafeLogger;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

/**
 * 隔离 AI 函数执行前后两个短事务，执行时不持有业务连接。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Service
public class AiLogicTraceService {

	private static final SafeLogger LOG = SafeLogger.getLogger(AiLogicTraceService.class);

	private final JooqAiLogicRunRepository repository;

	private final AiLogicService aiLogicService;

	/**
	 * @param repository 函数运行历史
	 * @param aiLogicService 校验函数访问范围
	 */
	public AiLogicTraceService(JooqAiLogicRunRepository repository, AiLogicService aiLogicService) {
		this.repository = repository;
		this.aiLogicService = aiLogicService;
	}

	/**
	 * @param actor 发起人
	 * @param id 函数标识
	 * @param release 正式版本，试跑为零
	 * @param requestId 唯一请求
	 */
	@Transactional
	public void start(AuthenticatedIdentity actor, String id, long release, String requestId) {
		this.repository.start(actor, id, release, requestId);
	}

	/**
	 * @param actor 发起人
	 * @param id 函数标识
	 * @param requestId 已受理的请求
	 * @param spans 终态执行轨迹，不含实际输入或输出
	 */
	@Transactional
	public void finish(AuthenticatedIdentity actor, String id, String requestId, List<AgentSpanDTO> spans) {
		this.repository.finish(actor, id, requestId, spans);
	}

	/**
	 * @param actor 发起人
	 * @param id 本人函数标识
	 * @param requestId 请求标识
	 * @return 单个请求的节点轨迹
	 */
	@Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
	public AgentTraceDTO trace(AuthenticatedIdentity actor, String id, String requestId) {
		this.aiLogicService.detail(actor, id, 0);
		AgentTraceDTO trace = this.repository.trace(actor, id, requestId);
		LOG.debug("读取 AI 函数轨迹 requestId={} spans={}", trace.requestId(), trace.spans().size());
		return trace;
	}

	/**
	 * @param actor 发起人
	 * @param id 本人函数标识
	 * @param page 当前页
	 * @param size 每页条数
	 * @return 包含试跑及发布版本调用的历史
	 */
	@Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
	public AccessPage<AiLogicRunSummaryDTO> list(AuthenticatedIdentity actor, String id, int page, int size) {
		PageRequest.validateSearch("", page, size);
		this.aiLogicService.detail(actor, id, 0);
		return this.repository.list(actor, id, page, size);
	}

}
