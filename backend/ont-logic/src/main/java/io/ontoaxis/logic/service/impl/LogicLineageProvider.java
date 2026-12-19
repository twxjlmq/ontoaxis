package io.ontoaxis.logic.service.impl;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import io.ontoaxis.core.dto.LineageInputDTO;
import io.ontoaxis.core.dto.LineageNodeDTO;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.core.service.ExecutionResourceProvider;
import io.ontoaxis.core.service.LineageProvider;
import io.ontoaxis.core.util.SafeLogger;
import io.ontoaxis.logic.dto.LogicArgumentDTO;
import io.ontoaxis.logic.dto.LogicBlockDTO;
import io.ontoaxis.logic.dto.LogicDefinitionDTO;
import io.ontoaxis.logic.enums.LogicOperator;
import io.ontoaxis.logic.repository.impl.JooqLogicCatalogRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 函数血缘只携带允许查看的引用，不向图查询暴露配置值、参数或正文。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Service
public class LogicLineageProvider implements LineageProvider, ExecutionResourceProvider {

	private static final SafeLogger LOG = SafeLogger.getLogger(LogicLineageProvider.class);

	private final JooqLogicCatalogRepository jooqLogicCatalogRepository;

	/**
	 * @param jooqLogicCatalogRepository 当前负责人函数定义和发布版本
	 */
	public LogicLineageProvider(JooqLogicCatalogRepository jooqLogicCatalogRepository) {
		this.jooqLogicCatalogRepository = jooqLogicCatalogRepository;
	}

	@Override
	@Transactional(readOnly = true)
	public List<LineageNodeDTO> nodes(AuthenticatedIdentity actor, Set<String> permissions, int limit) {
		if (!permissions.contains("logic:function:read") || limit <= 0)
			return List.of();
		List<LineageNodeDTO> nodes = this.jooqLogicCatalogRepository.lineage(actor, limit,
				definition -> inputs(definition, permissions));
		LOG.debug("汇总函数血缘 nodes={} limit={}", nodes.size(), limit);
		return nodes;
	}

	/**
	 * @param definition 本次读取的函数定义
	 * @param permissions 请求入口授权
	 * @return 绑定版本和上游资源标识
	 */
	List<LineageInputDTO> inputs(LogicDefinitionDTO definition, Set<String> permissions) {
		if (!permissions.containsAll(Set.of("object:type:read", "object:instance:read")))
			return List.of();
		return definition.inputs()
			.stream()
			.filter(input -> "OBJECT_SET".equals(input.type()) && input.typeId() != null && !input.typeId().isBlank())
			.map(input -> new LineageInputDTO("OBJECT", input.typeId(), 0, "集合参数",
					properties(definition, input.name())))
			.distinct()
			.toList();
	}

	/** 只从聚合块的维度及度量位置读取属性，跳过操作符和所有普通文本常量。 */
	private List<String> properties(LogicDefinitionDTO definition, String input) {
		Set<String> fields = new LinkedHashSet<>();
		for (LogicBlockDTO block : definition.blocks()) {
			int count = switch (block.operator()) {
				case "SET_AGGREGATE_2D" -> LogicOperator.SET_AGGREGATE_2D.arity();
				case "SET_AGGREGATE_3D" -> LogicOperator.SET_AGGREGATE_3D.arity();
				default -> 0;
			};
			List<LogicArgumentDTO> args = block.arguments();
			if (count == 0 || args.size() != count || !"REF".equals(args.getFirst().kind())
					|| !input.equals(args.getFirst().value()))
				continue;
			for (int index = 1; index < count; index++) {
				LogicArgumentDTO arg = args.get(index);
				if (index != count - 2 && "STRING".equals(arg.kind()) && !arg.value().isBlank())
					fields.add(arg.value());
			}
		}
		return List.copyOf(fields);
	}

	@Override
	public Map<String, String> visibleExecutionNames(AuthenticatedIdentity actor, Set<String> permissions, String kind,
			List<String> ids) {
		if (!"FUNCTION".equals(kind) || ids.isEmpty() || !permissions.contains("logic:function:read"))
			return Map.of();
		return this.jooqLogicCatalogRepository.executionNames(actor, ids);
	}

}
