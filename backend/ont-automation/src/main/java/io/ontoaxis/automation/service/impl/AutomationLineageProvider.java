package io.ontoaxis.automation.service.impl;

import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

import io.ontoaxis.core.dto.LineageInputDTO;
import io.ontoaxis.core.dto.LineageNodeDTO;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.core.service.ExecutionResourceProvider;
import io.ontoaxis.core.service.LineageProvider;
import io.ontoaxis.core.util.SafeLogger;
import io.ontoaxis.automation.dto.AutomationDefinitionDTO;
import io.ontoaxis.automation.dto.AutomationStepDTO;
import io.ontoaxis.automation.repository.impl.JooqAutomationCatalogRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 自动化血缘只携带允许查看的引用，不向图查询暴露配置值、参数或正文。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Service
public class AutomationLineageProvider implements LineageProvider, ExecutionResourceProvider {

	private static final SafeLogger LOG = SafeLogger.getLogger(AutomationLineageProvider.class);

	private final JooqAutomationCatalogRepository jooqAutomationCatalogRepository;

	/**
	 * @param jooqAutomationCatalogRepository 当前负责人自动化定义和发布版本
	 */
	public AutomationLineageProvider(JooqAutomationCatalogRepository jooqAutomationCatalogRepository) {
		this.jooqAutomationCatalogRepository = jooqAutomationCatalogRepository;
	}

	@Override
	@Transactional(readOnly = true)
	public List<LineageNodeDTO> nodes(AuthenticatedIdentity actor, Set<String> permissions, int limit) {
		if (!permissions.contains("automation:rule:read") || limit <= 0)
			return List.of();
		List<LineageNodeDTO> nodes = this.jooqAutomationCatalogRepository.lineage(actor, limit,
				definition -> inputs(definition, permissions));
		LOG.debug("汇总自动化血缘 nodes={} limit={}", nodes.size(), limit);
		return nodes;
	}

	/**
	 * @param definition 本次读取的自动化定义
	 * @param permissions 请求入口授权
	 * @return 绑定版本和上游资源标识
	 */
	List<LineageInputDTO> inputs(AutomationDefinitionDTO definition, Set<String> permissions) {
		Set<LineageInputDTO> inputs = new LinkedHashSet<>();
		boolean objects = permissions.containsAll(Set.of("object:type:read", "object:instance:read"));
		boolean actions = objects && permissions.containsAll(Set.of("object:action:read", "object:link:read"));
		boolean functions = permissions.contains("logic:function:read");
		if (objects && permissions.contains("object:set:read") && definition.usesSavedSet())
			inputs.add(new LineageInputDTO("SET", definition.schedule().setId(), definition.schedule().setVersion(),
					"集合触发"));
		if (!definition.sourceId().isBlank()) {
			if ("DATASET".equals(definition.triggerType()) && permissions.contains("dataset:definition:read"))
				inputs.add(new LineageInputDTO("DATASET", definition.sourceId(), 0, "数据集触发"));
			if (objects && Set.of("OBJECT", "OBJECT_SET").contains(definition.triggerType()))
				inputs.add(new LineageInputDTO("OBJECT", definition.sourceId(), 0, "对象触发", properties(definition)));
		}
		if (definition.steps().isEmpty()) {
			if (functions && !definition.functionId().isBlank()) {
				inputs.add(
						new LineageInputDTO("FUNCTION", definition.functionId(), definition.functionRelease(), "调用函数"));
				if (objects)
					sets(inputs, definition.inputs().values());
			}
			if (actions && !definition.actionId().isBlank())
				inputs.add(new LineageInputDTO("ACTION", definition.actionId(), definition.actionVersion(), "调用动作"));
		}
		for (AutomationStepDTO step : definition.steps()) {
			if (step.refId().isBlank())
				continue;
			if ("AGENT".equals(step.kind()) && permissions.contains("aip:agent:read"))
				inputs.add(new LineageInputDTO("AGENT", step.refId(), step.version(), "调用助手"));
			if (functions && "FUNCTION".equals(step.kind())) {
				inputs.add(new LineageInputDTO("FUNCTION", step.refId(), step.version(), "调用函数"));
				if (objects)
					sets(inputs, step.bindings().values());
			}
			if (actions && "ACTION".equals(step.kind()))
				inputs.add(new LineageInputDTO("ACTION", step.refId(), step.version(), "调用动作"));
		}
		return List.copyOf(inputs);
	}

	/** 覆盖触发条件和未转义属性绑定，不解析用户文本或通知内容。 */
	private List<String> properties(AutomationDefinitionDTO definition) {
		Set<String> fields = new LinkedHashSet<>();
		if (!"ALWAYS".equals(definition.operator()) && !definition.field().isBlank())
			fields.add(definition.field());
		Stream<String> bindings = definition.steps().isEmpty()
				? Stream.concat(definition.inputs().values().stream(), definition.parameters().values().stream())
				: definition.steps().stream().flatMap(step -> step.bindings().values().stream());
		bindings.filter(value -> value.startsWith("$field.")).forEach(value -> fields.add(value.substring(7)));
		return List.copyOf(fields);
	}

	/**
	 * @param inputs 步骤依赖
	 * @param bindings 函数参数绑定，仅识别未转义的全类型集合
	 */
	private void sets(Set<LineageInputDTO> inputs, Collection<String> bindings) {
		for (String value : bindings)
			if (AutomationEffectService.ALL_OBJECTS.matcher(value).matches())
				inputs.add(new LineageInputDTO("OBJECT", value.substring("$all.".length()), 0, "函数集合参数"));
	}

	@Override
	public Map<String, String> visibleExecutionNames(AuthenticatedIdentity actor, Set<String> permissions, String kind,
			List<String> ids) {
		if (!"AUTOMATION".equals(kind) || ids.isEmpty() || !permissions.contains("automation:rule:read"))
			return Map.of();
		return this.jooqAutomationCatalogRepository.executionNames(actor, ids);
	}

}
