package io.ontoaxis.workshop.service.impl;

import java.util.ArrayList;
import java.util.HashMap;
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
import io.ontoaxis.workshop.dto.WorkshopAnalysisDTO;
import io.ontoaxis.workshop.dto.WorkshopControlDTO;
import io.ontoaxis.workshop.dto.WorkshopDefinitionDTO;
import io.ontoaxis.workshop.dto.WorkshopLayerDTO;
import io.ontoaxis.workshop.dto.WorkshopLayerFunctionDTO;
import io.ontoaxis.workshop.dto.WorkshopVariableDTO;
import io.ontoaxis.workshop.dto.WorkshopWidgetDTO;
import io.ontoaxis.workshop.repository.impl.JooqWorkshopAppRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 应用血缘只携带允许查看的引用，不向图查询暴露配置值、参数或正文。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Service
public class WorkshopLineageProvider implements LineageProvider, ExecutionResourceProvider {

	private static final SafeLogger LOG = SafeLogger.getLogger(WorkshopLineageProvider.class);

	private final JooqWorkshopAppRepository jooqWorkshopAppRepository;

	/**
	 * @param jooqWorkshopAppRepository 当前负责人应用定义和发布版本
	 */
	public WorkshopLineageProvider(JooqWorkshopAppRepository jooqWorkshopAppRepository) {
		this.jooqWorkshopAppRepository = jooqWorkshopAppRepository;
	}

	@Override
	@Transactional(readOnly = true)
	public List<LineageNodeDTO> nodes(AuthenticatedIdentity actor, Set<String> permissions, int limit) {
		if (!permissions.contains("workshop:app:read") || limit <= 0)
			return List.of();
		List<LineageNodeDTO> nodes = this.jooqWorkshopAppRepository.lineage(actor, limit,
				definition -> inputs(definition, permissions));
		LOG.debug("汇总应用血缘 nodes={} limit={}", nodes.size(), limit);
		return nodes;
	}

	/**
	 * @param definition 本次读取的应用定义
	 * @param permissions 请求入口授权
	 * @return 绑定版本和上游资源标识
	 */
	List<LineageInputDTO> inputs(WorkshopDefinitionDTO definition, Set<String> permissions) {
		Set<LineageInputDTO> inputs = new LinkedHashSet<>();
		Map<String, WorkshopVariableDTO> sets = new HashMap<>();
		boolean objects = permissions.containsAll(Set.of("object:type:read", "object:instance:read"));
		boolean actions = objects && permissions.containsAll(Set.of("object:action:read", "object:link:read"));
		boolean functions = permissions.contains("logic:function:read");
		if (objects) {
			for (WorkshopVariableDTO variable : definition.variables()) {
				if (!"OBJECT_SET".equals(variable.kind()) || variable.typeId().isBlank())
					continue;
				sets.put(variable.id(), variable);
				source(inputs, sets, variable.id(), label("变量", variable.name(), variable.id()), List.of(),
						permissions);
			}
		}
		definition.pages()
			.stream()
			.flatMap(page -> page.sections().stream())
			.flatMap(section -> section.widgets().stream())
			.forEach(widget -> {
				String label = label("组件", widget.name(), widget.id());
				if (!widget.refId().isBlank()
						&& (actions && "ACTION".equals(widget.kind()) || functions && "FUNCTION".equals(widget.kind())
								|| permissions.contains("aip:agent:read") && "AGENT".equals(widget.kind())))
					inputs.add(new LineageInputDTO(widget.kind(), widget.refId(), widget.version(), label));
				if (objects) {
					control(inputs, sets, widget.control(), label, permissions);
					bindings(inputs, sets, widget.bindings(), label, permissions);
				}
				analysis(inputs, sets, widget, label, permissions);
			});
		return List.copyOf(inputs);
	}

	/** 面板按标签聚合依赖。应用内标识唯一，可区分不同页面的同名组件及同名集合变量。 */
	private String label(String kind, String name, String id) {
		return kind + " · " + (name.isBlank() ? "" : name + " ") + "[" + id + "]";
	}

	/** 普通组件与图层分别按所属集合记录属性。附加图层允许使用另一种对象类型。 */
	private void analysis(Set<LineageInputDTO> inputs, Map<String, WorkshopVariableDTO> sets, WorkshopWidgetDTO widget,
			String label, Set<String> permissions) {
		WorkshopAnalysisDTO analysis = widget.analysis();
		List<String> fields = fields(widget.fields(), widget.bindings());
		if (analysis != null) {
			if (analysis.function() == null) {
				fields.add(analysis.measure());
				analysis.series().forEach(item -> fields.add(item.measure()));
			}
			else {
				layer(inputs, sets, analysis.function(), label, permissions);
				fields.addAll(fields(List.of(), analysis.function().bindings()));
			}
			for (WorkshopLayerDTO layer : analysis.layers()) {
				List<String> extra = new ArrayList<>(layer.fields());
				if (layer.function() == null)
					extra.add(layer.measure());
				else {
					layer(inputs, sets, layer.function(), label, permissions);
					extra.addAll(fields(List.of(), layer.function().bindings()));
				}
				source(inputs, sets, layer.source(), label, extra, permissions);
			}
		}
		source(inputs, sets, widget.source(), label, fields, permissions);
	}

	/** 只有以单个美元符号开头的属性表达式才指向对象字段。 */
	private List<String> fields(List<String> visible, Map<String, String> bindings) {
		List<String> fields = new ArrayList<>(visible);
		for (String expression : bindings.values())
			if (expression.startsWith("$field."))
				fields.add(expression.substring(7));
		return fields;
	}

	/** 下拉选项与筛选输出可以指向两个不同的集合。 */
	private void control(Set<LineageInputDTO> inputs, Map<String, WorkshopVariableDTO> sets, WorkshopControlDTO control,
			String label, Set<String> permissions) {
		if (control == null)
			return;
		if (control.optionsProperty() != null)
			source(inputs, sets, control.optionsSource(), label, List.of(control.optionsProperty()), permissions);
		if (control.filterProperty() != null)
			source(inputs, sets, control.filterSource(), label, List.of(control.filterProperty()), permissions);
	}

	/** 主图层和附加图层共用发布函数及其输入绑定。 */
	private void layer(Set<LineageInputDTO> inputs, Map<String, WorkshopVariableDTO> sets,
			WorkshopLayerFunctionDTO function, String label, Set<String> permissions) {
		if (permissions.contains("logic:function:read") && !function.refId().isBlank())
			inputs.add(new LineageInputDTO("FUNCTION", function.refId(), function.version(), label));
		bindings(inputs, sets, function.bindings(), label, permissions);
	}

	/** 仅提取函数的集合输入与助手的集合输出，忽略文本变量和常量。 */
	private void bindings(Set<LineageInputDTO> inputs, Map<String, WorkshopVariableDTO> sets,
			Map<String, String> bindings, String label, Set<String> permissions) {
		for (String value : bindings.values())
			if (value.startsWith("$set.") || value.startsWith("$output."))
				source(inputs, sets, value.substring(value.indexOf('.') + 1), label, List.of(), permissions);
	}

	/** 保留组件到实际对象类型及集合的引用，不将集合标识或成员带入显示标签。 */
	private void source(Set<LineageInputDTO> inputs, Map<String, WorkshopVariableDTO> sets, String id, String label,
			List<String> fields, Set<String> permissions) {
		WorkshopVariableDTO set = sets.get(id);
		if (set == null)
			return;
		inputs.add(new LineageInputDTO("OBJECT", set.typeId(), 0, label,
				fields.stream().filter(name -> name != null && !name.isBlank()).distinct().toList()));
		if (permissions.contains("object:set:read") && !set.savedSetId().isEmpty())
			inputs.add(new LineageInputDTO("SET", set.savedSetId(), set.savedSetVersion(), label));
	}

	@Override
	public Map<String, String> visibleExecutionNames(AuthenticatedIdentity actor, Set<String> permissions, String kind,
			List<String> ids) {
		if (!"WORKSHOP".equals(kind) || ids.isEmpty() || !permissions.contains("workshop:app:read"))
			return Map.of();
		return this.jooqWorkshopAppRepository.executionNames(actor, ids);
	}

}
