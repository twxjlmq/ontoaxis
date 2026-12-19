package io.ontoaxis.object.service.impl;

import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.TreeMap;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.core.util.SafeLogger;
import io.ontoaxis.object.config.GraphProperties;
import io.ontoaxis.object.dto.GraphQueryDTO;
import io.ontoaxis.object.dto.GraphPathDTO;
import io.ontoaxis.object.dto.GraphResultDTO;
import io.ontoaxis.object.dto.GraphTraversalDTO;
import io.ontoaxis.object.repository.impl.JooqGraphProjectionRepository;
import io.ontoaxis.object.repository.impl.JooqGraphQueryRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

/**
 * 图库请求前后分别读取 PG 快照，避免持有长事务。范围、类型和进度变化都会使旧候选失效。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Service
public class GraphSnapshotService {

	private final ObjectSecurityService security;

	private static final SafeLogger LOG = SafeLogger.getLogger(GraphSnapshotService.class);

	private final JooqGraphQueryRepository jooqGraphQueryRepository;

	private final JooqGraphProjectionRepository jooqGraphProjectionRepository;

	private final GraphProperties graphProperties;

	/**
	 * @param security 对象端点授权
	 * @param jooqGraphQueryRepository 关联与对象读取
	 * @param jooqGraphProjectionRepository 投影可用性核验
	 * @param graphProperties 候选上限
	 */
	public GraphSnapshotService(JooqGraphQueryRepository jooqGraphQueryRepository,
			JooqGraphProjectionRepository jooqGraphProjectionRepository, GraphProperties graphProperties,
			ObjectSecurityService security) {
		this.security = security;
		this.jooqGraphQueryRepository = jooqGraphQueryRepository;
		this.jooqGraphProjectionRepository = jooqGraphProjectionRepository;
		this.graphProperties = graphProperties;
	}

	/**
	 * @param actor 当前负责人
	 * @param query 校验起点、类型链及可选终点的视图查询
	 */
	@Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
	public void validate(AuthenticatedIdentity actor, GraphQueryDTO query) {
		var plans = security.authorized(actor);
		var traversal = this.jooqGraphQueryRepository.validate(actor, query, null, null, plans);
		if (!query.targetId().isEmpty())
			this.jooqGraphQueryRepository.requireTarget(traversal, query.targetId(), plans);
	}

	/**
	 * @param actor 当前负责人
	 * @param query 有界遍历请求
	 * @return 已校验的类型链和进度
	 */
	@Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
	public GraphTraversalDTO prepare(AuthenticatedIdentity actor, GraphQueryDTO query) {
		var plans = security.authorized(actor);
		var path = jooqGraphQueryRepository.validate(actor, query, jooqGraphProjectionRepository.checkpoint(actor),
				null, plans);
		// 受保护路径先应用数据库行权限，避免不可见候选影响图库上限。
		if (path.types().stream().anyMatch(security::protectedType))
			return new GraphTraversalDTO(path.start(), path.links(), path.types(), path.reverse(), path.at(), null);
		return path;
	}

	/**
	 * @param actor 当前负责人
	 * @param query 分页与查询范围
	 * @param before 图遍历前的授权类型链，PG 独立计划可为空
	 * @param candidates 图候选边标识，为空时执行 PG 独立计划
	 * @return 一致范围内的去重终点及代表路径
	 */
	@Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
	public GraphResultDTO read(AuthenticatedIdentity actor, GraphQueryDTO query, GraphTraversalDTO before,
			List<List<String>> candidates) {
		var checkpoint = candidates == null ? null : jooqGraphProjectionRepository.checkpoint(actor);
		var plans = security.authorized(actor);
		var after = jooqGraphQueryRepository.validate(actor, query, checkpoint, before == null ? null : before.at(),
				plans);
		boolean hybrid = candidates != null && before != null && before.equals(after)
				&& after.types().stream().noneMatch(security::protectedType);
		var paths = jooqGraphQueryRepository.paths(actor, after, hybrid ? candidates : null, plans);
		if (hybrid && paths.size() != candidates.size()) {
			LOG.warn("图库候选未通过 PG 核验，改用完整 PG 计划");
			paths = jooqGraphQueryRepository.paths(actor, after, null, plans);
			hybrid = false;
		}
		if (paths.size() > graphProperties.maxPaths())
			throw new BusinessException(422, "GRAPH_LIMIT", "候选路径超过上限，请缩小关联范围");
		var distinct = new TreeMap<String, GraphPathDTO>();
		var order = Comparator.comparing((GraphPathDTO p) -> String.join("/", p.edgeIds()));
		// 先完成授权、路径数量限制和图库候选复核，两个计划再使用相同的可见标题筛选终点。
		String keyword = query.search().strip().toLowerCase(Locale.ROOT);
		for (var path : paths) {
			var target = path.nodes().getLast();
			if (!query.targetId().isEmpty() && !target.id().equalsIgnoreCase(query.targetId()))
				continue;
			if (!keyword.isEmpty() && !target.title().toLowerCase(Locale.ROOT).contains(keyword))
				continue;
			distinct.merge(target.id(), path, (a, b) -> order.compare(a, b) <= 0 ? a : b);
		}
		var items = distinct.values()
			.stream()
			.sorted(Comparator.comparing((GraphPathDTO p) -> p.nodes().getLast().title())
				.thenComparing(p -> p.nodes().getLast().id()))
			.skip((long) (query.page() - 1) * query.pageSize())
			.limit(query.pageSize())
			.toList();
		String plan = hybrid ? "NEO4J" : "POSTGRESQL";
		LOG.debug("路径查询完成 hops={} plan={} candidates={} targets={}", query.linkTypeIds().size(), plan, paths.size(),
				distinct.size());
		return new GraphResultDTO(plan, distinct.size(), items);
	}

}
