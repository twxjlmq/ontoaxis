package io.ontoaxis.pipeline.service.impl;

import java.time.Instant;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.pagination.AccessPage;
import io.ontoaxis.core.pagination.PageRequest;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.core.util.SafeLogger;
import io.ontoaxis.dataconnection.service.DataConnectionService;
import io.ontoaxis.pipeline.dto.FlowDetailDTO;
import io.ontoaxis.pipeline.dto.FlowFaultDTO;
import io.ontoaxis.pipeline.dto.FlowInputDTO;
import io.ontoaxis.pipeline.dto.FlowIssueDTO;
import io.ontoaxis.pipeline.dto.FlowNodeDTO;
import io.ontoaxis.pipeline.dto.FlowSummaryDTO;
import io.ontoaxis.pipeline.dto.SaveFlowDTO;
import io.ontoaxis.pipeline.repository.impl.JooqFlowRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 本地管道事务。编译、远程查询与质量计算均在进入写事务前完成。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Service
public class FlowCatalogService {

	private static final SafeLogger LOG = SafeLogger.getLogger(FlowCatalogService.class);

	private final JooqFlowRepository flowRepository;

	private final DataConnectionService dataConnectionService;

	/**
	 * @param flowRepository 管道元数据仓储
	 * @param dataConnectionService 部署时确认原始表引用
	 */
	public FlowCatalogService(JooqFlowRepository flowRepository, DataConnectionService dataConnectionService) {
		this.flowRepository = flowRepository;
		this.dataConnectionService = dataConnectionService;
	}

	/** 按当前负责人搜索。 */
	public AccessPage<FlowSummaryDTO> list(AuthenticatedIdentity actor, String query, int page, int size) {
		PageRequest.validateSearch(query, page, size);
		return this.flowRepository.list(actor, query.strip(), page, size);
	}

	/** 读取指定规则快照或工作规则图。 */
	public FlowDetailDTO detail(AuthenticatedIdentity actor, String id, Long release) {
		return release == null ? this.flowRepository.draft(actor, id)
				: this.flowRepository.visibleDeployment(actor, id, release).flow();
	}

	/** 规则图可保留未连接的节点，但不能出现标识冲突或非法画布数据。 */
	@Transactional
	public FlowDetailDTO save(AuthenticatedIdentity actor, String id, SaveFlowDTO body) {
		if (body.name() == null || body.name().isBlank() || body.name().length() > 80
				|| body.description().length() > 500 || body.nodes().size() > 32 || body.version() < 0
				|| (id == null && body.version() != 0))
			throw new BusinessException(400, "INVALID_FLOW_DRAFT", "管道名称、版本或节点数量不合法");
		FlowBindings.checkSize(body.nodes());
		Set<String> ids = new HashSet<>();
		for (FlowNodeDTO node : body.nodes()) {
			if (!ids.add(node.id()) || !Double.isFinite(node.x()) || !Double.isFinite(node.y())
					|| Math.abs(node.x()) > 1000000 || Math.abs(node.y()) > 1000000)
				throw new BusinessException(422, "INVALID_FLOW_DRAFT", "画布坐标异常或节点标识重复");
		}
		if (id == null)
			id = this.flowRepository.insert(actor, body);
		else
			this.flowRepository.update(actor, id, body);
		LOG.info("保存清洗规则图 flowId={} nodes={} oldVersion={}", id, body.nodes().size(), body.version());
		return this.flowRepository.draft(actor, id);
	}

	/** 只有已验证的规则图版本可在一个事务内切换部署指针。 */
	@Transactional
	public FlowDetailDTO publish(AuthenticatedIdentity actor, String id, long version, List<FlowInputDTO> inputs) {
		this.flowRepository.publish(actor, id, version, inputs);
		FlowDetailDTO current = this.flowRepository.draft(actor, id);
		// 同一来源可能多次参与关联，只登记一次。按固定顺序取得原始表引用，失败回滚本次部署。
		for (FlowInputDTO input : inputs.stream()
			.distinct()
			.sorted(Comparator.comparing(FlowInputDTO::tableId))
			.toList()) {
			this.dataConnectionService.retain(actor, input.sourceId(), input.tableId(), input.sourceVersion(),
					input.fingerprint(), current.id(), current.publishedVersion());
		}
		LOG.info("部署清洗规则 flowId={} release={} sources={}", id, current.publishedVersion(), inputs.size());
		return current;
	}

	/** 删除管道，保留数据集仍需读取的已部署版本。 */
	@Transactional
	public void remove(AuthenticatedIdentity actor, String id, long version) {
		this.flowRepository.remove(actor, id, version);
		LOG.info("删除管道 flowId={} version={}", id, version);
	}

	/** 在同一短事务保存运行结论与问题，不保存查询结果。 */
	@Transactional
	public void recordRun(AuthenticatedIdentity actor, String runId, String id, long release, Instant started,
			int count, String outcome, List<FlowFaultDTO> faults) {
		this.flowRepository.insertRun(actor, runId, id, release, started, count, outcome, faults);
		LOG.info("记录管道执行 flowId={} release={} runId={} count={} outcome={} issues={}", id, release, runId, count,
				outcome, faults.size());
	}

	/** 按发现时间倒序查询问题。 */
	public AccessPage<FlowIssueDTO> issues(AuthenticatedIdentity actor, String id, int page, int size) {
		PageRequest.validateSearch("", page, size);
		return this.flowRepository.issues(actor, id, page, size);
	}

}
