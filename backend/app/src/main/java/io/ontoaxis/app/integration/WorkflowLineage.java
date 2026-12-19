package io.ontoaxis.app.integration;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.UUID;
import java.util.List;
import java.util.HashMap;
import java.util.Set;

import io.ontoaxis.app.vo.LineageEvaluationVO;
import io.ontoaxis.app.vo.LineageGraphVO;
import io.ontoaxis.app.vo.LineageInputVO;
import io.ontoaxis.app.vo.LineageNodeVO;
import io.ontoaxis.core.dto.EffectiveAuthorizationDTO;
import io.ontoaxis.core.dto.LineageNodeDTO;
import io.ontoaxis.core.service.LineageProvider;
import io.ontoaxis.core.service.LineageVisibility;
import io.ontoaxis.core.util.SafeLogger;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * 汇总业务模块已授权的资源，只向页面提供两端都可见的连线。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Component
public class WorkflowLineage implements LineageVisibility {

	private static final SafeLogger LOG = SafeLogger.getLogger(WorkflowLineage.class);

	private final List<LineageProvider> providers;

	private final int limit;

	/**
	 * @param providers 各模块的公开依赖查询
	 * @param limit 每个模块最多展示的节点数
	 */
	public WorkflowLineage(List<LineageProvider> providers,
			@Value("${ontoaxis.lineage.max-nodes-per-module:500}") int limit) {
		this.providers = List.copyOf(providers);
		if (limit < 1 || limit > 10000)
			throw new IllegalArgumentException("每个模块的血缘节点数应在 1 至 10000 之间");
		this.limit = limit;
	}

	/**
	 * @param grant 当前请求的身份和权限
	 * @return 两端均授权的资源和可达关系
	 */
	public LineageGraphVO graph(EffectiveAuthorizationDTO grant) {
		var nodes = new ArrayList<LineageNodeDTO>();
		var visible = new HashMap<Resource, Set<String>>();
		boolean truncated = false;
		for (var provider : this.providers) {
			var page = provider.nodes(grant.identity(), grant.permissions(), this.limit + 1);
			truncated |= page.size() > this.limit;
			for (var node : page.subList(0, Math.min(this.limit, page.size()))) {
				if (visible.putIfAbsent(new Resource(node.kind(), node.id()), Set.copyOf(node.properties())) == null)
					nodes.add(node);
			}
		}
		var sources = new HashMap<Resource, List<LineageNodeDTO>>();
		// 只计算同一对象与同类事件的候选，所有自动化共享同一条边数预算。
		var suggestions = new HashMap<String, List<LineageInputVO>>();
		int remaining = this.limit * 4;
		for (var n : nodes)
			if ("ACTION".equals(n.kind()) && n.event() != null) {
				for (String kind : List.of(n.event().kind(), "ANY"))
					sources.computeIfAbsent(new Resource(kind, n.event().typeId()), key -> new ArrayList<>()).add(n);
			}
		for (var node : nodes) {
			if (!"AUTOMATION".equals(node.kind()))
				continue;
			var hits = potential(node, sources, visible, remaining);
			if (hits.size() > remaining) {
				truncated = true;
				hits = hits.subList(0, remaining);
			}
			suggestions.put(node.id(), List.copyOf(hits));
			remaining -= hits.size();
		}
		var result = nodes.stream()
			.map(node -> new LineageNodeVO(node.kind(), node.id(), node.name(), node.version(), node.status(),
					node.inputs()
						.stream()
						.filter(ref -> visible.containsKey(new Resource(ref.kind(), ref.id())))
						.map(ref -> new LineageInputVO(ref.kind(), ref.id(), ref.version(), ref.label(),
								ref.properties()
									.stream()
									.filter(visible.get(new Resource(ref.kind(), ref.id()))::contains)
									.distinct()
									.toList()))
						.distinct()
						.toList(),
					LineageEvaluationVO.from(node.evaluation()), node.properties(),
					"AUTOMATION".equals(node.kind()) ? suggestions.get(node.id()) : List.of()))
			.toList();
		LOG.debug("汇总工作流血缘 providers={} nodes={} truncated={}", providers.size(), result.size(), truncated);
		// 本机视图按身份源和主体隔离。此键只用于布局命名，不承担任何资源授权。
		var actor = grant.identity();
		String scope = actor.issuer().length() + ":" + actor.issuer() + actor.subject();
		String viewerKey = UUID.nameUUIDFromBytes(scope.getBytes(StandardCharsets.UTF_8)).toString();
		return new LineageGraphVO(result, truncated, viewerKey);
	}

	/** 订阅按事件类型匹配。条件字段是对事件快照的判断，不能按动作入参是否修改该字段排除候选项。 */
	private List<LineageInputVO> potential(LineageNodeDTO target, java.util.Map<Resource, List<LineageNodeDTO>> sources,
			java.util.Map<Resource, Set<String>> visible, int remaining) {
		var event = target.event();
		if (!"AUTOMATION".equals(target.kind()) || event == null
				|| target.inputs()
					.stream()
					.noneMatch(ref -> "OBJECT".equals(ref.kind()) && event.typeId().equals(ref.id())
							&& "对象触发".equals(ref.label())))
			return List.of();
		var fields = visible.get(new Resource("OBJECT", event.typeId()));
		if (fields == null || !event.field().isEmpty() && !fields.contains(event.field()))
			return List.of();
		return sources.getOrDefault(new Resource(event.kind(), event.typeId()), List.of())
			.stream()
			.limit(remaining + 1L)
			.map(n -> new LineageInputVO("ACTION", n.id(), n.version(), "潜在触发源",
					event.field().isEmpty() ? List.of() : List.of(event.field())))
			.toList();
	}

	@Override
	public Set<String> keys(EffectiveAuthorizationDTO grant) {
		return this.providers.stream().flatMap(provider -> {
			List<LineageNodeDTO> nodes = provider.nodes(grant.identity(), grant.permissions(), this.limit);
			return nodes.stream().limit(this.limit);
		}).map(n -> n.kind() + ":" + n.id()).collect(java.util.stream.Collectors.toUnmodifiableSet());
	}

	private record Resource(String kind, String id) {
	}

}
