package io.ontoaxis.workshop.service.impl;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.function.Function;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;

import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.util.SafeLogger;
import io.ontoaxis.object.dto.ObjectQueryDTO;
import io.ontoaxis.object.enums.ObjectSetOperator;
import io.ontoaxis.object.dto.ObjectSetStepDTO;
import io.ontoaxis.workshop.dto.WorkshopDefinitionDTO;
import io.ontoaxis.workshop.dto.WorkshopVariableDTO;
import io.ontoaxis.workshop.dto.WorkshopWidgetDTO;

/**
 * 按已保存的应用定义校验函数参数的集合结构。对象服务继续负责属性、筛选值和可见范围。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
final class WorkshopSetQueries {

	private static final SafeLogger LOG = SafeLogger.getLogger(WorkshopSetQueries.class);

	private final Map<String, WorkshopVariableDTO> variables = new HashMap<>();

	private static final ObjectSetStepDTO INTERSECTION = new ObjectSetStepDTO(ObjectSetOperator.INTERSECT, "",
			List.of(), null);

	private final Function<WorkshopVariableDTO, ObjectQueryDTO> reader;

	private final Map<String, List<ObjectSetStepDTO>> saved = new HashMap<>();

	private final Set<String> selections = new HashSet<>();

	/**
	 * @param reader 固定版本的可见查询
	 * @param definition 已验证变量依赖及多选输出的应用快照
	 */
	private WorkshopSetQueries(WorkshopDefinitionDTO definition, Function<WorkshopVariableDTO, ObjectQueryDTO> reader) {
		this.reader = reader;
		for (var variable : definition.variables())
			this.variables.put(variable.id(), variable);
		for (var page : definition.pages())
			for (var section : page.sections())
				for (var widget : section.widgets()) {
					if ("OBJECT_SELECTOR".equals(widget.kind()))
						this.selections.add(widget.selection());
					this.selections.addAll(agentOutputs(widget));
				}
	}

	/**
	 * @param widget 配置或运行时的组件
	 * @return 助手显式绑定的输出集合。保留重复项供配置校验拒绝多个写入来源。
	 */
	static List<String> agentOutputs(WorkshopWidgetDTO widget) {
		if (!"AGENT".equals(widget.kind()))
			return List.of();
		return widget.bindings()
			.values()
			.stream()
			.filter(binding -> binding.startsWith("$output."))
			.map(binding -> binding.substring("$output.".length()))
			.toList();
	}

	/**
	 * 一个集合可绑定多个参数，但同一次调用只能提供一份条件。
	 * @param definition 已保存的应用快照
	 * @param bindings 函数输入名到参数表达式的映射
	 * @param reader 本人的固定版本集合查询
	 * @param queries 按变量标识提供的前端查询
	 * @return 按函数输入名排列的集合参数，不含普通标量
	 */
	static Map<String, ObjectQueryDTO> resolve(WorkshopDefinitionDTO definition, Map<String, String> bindings,
			Map<String, ObjectQueryDTO> queries, Function<WorkshopVariableDTO, ObjectQueryDTO> reader) {
		Map<String, ObjectQueryDTO> sets = new HashMap<>();
		Set<String> required = new HashSet<>();
		bindings.forEach((name, expression) -> {
			if (expression.startsWith("$set.")) {
				String id = expression.substring(5);
				required.add(id);
				sets.put(name, queries.get(id));
			}
		});
		if (!required.equals(queries.keySet()))
			throw invalid("VARIABLES");
		if (!required.isEmpty()) {
			WorkshopSetQueries validator = new WorkshopSetQueries(definition, reader);
			queries.forEach(validator::validate);
		}
		return sets;
	}

	/**
	 * @param id 已绑定变量
	 * @param query 前端为选择器输出、助手输出及派生或固定集合提供后缀表达式
	 */
	private void validate(String id, ObjectQueryDTO query) {
		var steps = query.expression().iterator();
		if (this.variables.get(id).transform() != null || this.selections.contains(id)
				|| !this.variables.get(id).savedSetId().isEmpty())
			checkStep(id, steps, new HashMap<>());
		if (steps.hasNext())
			throw invalid("EXTRA_STEP");
	}

	/**
	 * 按定义先左后右消费步骤，避免派生集合被替换为基础全集。多选即使没有选择也必须提供空标识列表。
	 * @param id 当前变量
	 * @param steps 尚未消费的表达式
	 * @param seen 当前表达式中已出现的变量，重复引用必须使用同一条件
	 */
	private void checkStep(String id, Iterator<ObjectSetStepDTO> steps, Map<String, ObjectSetStepDTO> seen) {
		var transform = this.variables.get(id).transform();
		if (transform != null) {
			checkStep(transform.left(), steps, seen);
			checkStep(transform.right(), steps, seen);
		}
		var prefix = prefix(this.variables.get(id));
		for (var fixed : prefix)
			if (!steps.hasNext() || !fixed.equals(steps.next()))
				throw invalid("SAVED_SET_MISMATCH");
		if (!steps.hasNext())
			throw invalid("MISSING_STEP");
		var step = steps.next();
		String operator = transform == null ? "MATCH" : transform.kind();
		if (!operator.equals(step.operator().name()))
			throw invalid("OPERATOR");
		if ((step.ids() != null) != this.selections.contains(id))
			throw invalid("SELECTION");
		if (!prefix.isEmpty() && (!steps.hasNext() || !INTERSECTION.equals(steps.next())))
			throw invalid("SAVED_SET_INTERSECTION");
		var previous = seen.putIfAbsent(id, step);
		if (previous != null && !previous.equals(step))
			throw invalid("CONFLICTING_STEP");
	}

	/**
	 * 发布时将固定集合展开，避免发布后才发现集合表达式过长。
	 * @param definition 通过变量依赖校验的应用定义
	 * @param reader 当前主体的集合读取入口
	 */
	static void validateSizes(WorkshopDefinitionDTO definition, Function<WorkshopVariableDTO, ObjectQueryDTO> reader) {
		if (definition.variables().stream().noneMatch(v -> !v.savedSetId().isEmpty()))
			return;
		var check = new WorkshopSetQueries(definition, reader);
		Map<String, Integer> sizes = new HashMap<>();
		for (var variable : definition.variables())
			if ("OBJECT_SET".equals(variable.kind()))
				check.size(variable.id(), sizes);
	}

	/**
	 * @return 组合表达式中本变量占用的步骤数
	 */
	private int size(String id, Map<String, Integer> sizes) {
		if (sizes.containsKey(id))
			return sizes.get(id);
		var variable = this.variables.get(id);
		var transform = variable.transform();
		var fixed = prefix(variable);
		int length = 1 + (fixed.isEmpty() ? 0 : fixed.size() + 1);
		if (transform != null)
			length += size(transform.left(), sizes) + size(transform.right(), sizes);
		if (length > 31)
			throw invalid("SAVED_SET_DEPTH");
		sizes.put(id, length);
		return length;
	}

	/**
	 * @param variable 基础变量
	 * @return 固定集合约束。运行时筛选仅在此范围内继续求交。
	 */
	private List<ObjectSetStepDTO> prefix(WorkshopVariableDTO variable) {
		if (variable.savedSetId().isEmpty())
			return List.of();
		return this.saved.computeIfAbsent(variable.id(), id -> {
			var query = this.reader.apply(variable);
			List<ObjectSetStepDTO> result = new ArrayList<>(query.expression());
			if (result.isEmpty() || !query.search().isEmpty() || !query.filters().isEmpty()) {
				result.add(new ObjectSetStepDTO(ObjectSetOperator.MATCH, query.search(), query.filters(), null));
				if (result.size() > 1)
					result.add(INTERSECTION);
			}
			if (!query.keyword().isEmpty()) {
				result.add(new ObjectSetStepDTO(ObjectSetOperator.MATCH, query.keyword(), List.of(), null));
				result.add(INTERSECTION);
			}
			return List.copyOf(result);
		});
	}

	/**
	 * @param reason 不含变量名和筛选值的原因分类
	 * @return 不向调用者泄露集合结构的错误
	 */
	private static BusinessException invalid(String reason) {
		LOG.debug("Workshop 函数集合条件与绑定不符 reason={}", reason);
		return new BusinessException(422, "WORKSHOP_SET_INVALID", "请按已保存的函数绑定提供对象集合条件");
	}

}
