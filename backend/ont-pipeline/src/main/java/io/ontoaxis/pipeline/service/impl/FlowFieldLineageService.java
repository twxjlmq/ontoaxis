package io.ontoaxis.pipeline.service.impl;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.core.util.SafeLogger;
import io.ontoaxis.dataconnection.service.DataConnectionService;
import io.ontoaxis.pipeline.compiler.FlowCompiler;
import io.ontoaxis.pipeline.dto.FlowExpressionDTO;
import io.ontoaxis.pipeline.dto.FlowFieldLineageDTO;
import io.ontoaxis.pipeline.dto.FlowInputDTO;
import io.ontoaxis.pipeline.dto.FlowNodeDTO;
import io.ontoaxis.pipeline.dto.FlowStepDTO;
import io.ontoaxis.pipeline.dto.PipelinePlanDTO;
import io.ontoaxis.pipeline.service.FlowFieldLineageReader;

import org.springframework.stereotype.Service;

/**
 * 在部署时的规则图上回溯字段值。
 * <p>
 * 仅在单次请求中缓存节点和原始表结构，分支合流不会重复遍历共同祖先。 只读取本地登记的元数据，不执行计划中的 SQL
 * 或调用模型。来源版本或结构与发布时不一致时，保留其他可证实的分支。
 * </p>
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Service
public class FlowFieldLineageService implements FlowFieldLineageReader {

	private static final SafeLogger LOG = SafeLogger.getLogger(FlowFieldLineageService.class);

	private static final Path UNKNOWN = new Path(List.of(), List.of(), false);

	private final FlowCatalogService flowCatalogService;

	private final DataConnectionService dataConnectionService;

	/**
	 * 建立管道快照与数据源登记信息的读取入口。
	 * @param flowCatalogService 可见的固定发布快照
	 * @param dataConnectionService 已登记原始表结构
	 */
	public FlowFieldLineageService(FlowCatalogService flowCatalogService, DataConnectionService dataConnectionService) {
		this.flowCatalogService = flowCatalogService;
		this.dataConnectionService = dataConnectionService;
	}

	/**
	 * 校验整图后仅展开指定输出的上游，按依赖顺序汇总字段的来源路径。
	 * @param actor 已获数据集、管道和数据源查看权限的主体
	 * @param plan 数据集修订绑定的执行计划
	 * @return 与固定输出字段同序的来源及节点，无法证明的分支明确标为不完整
	 * @throws BusinessException 固定发布版本不可访问或元数据服务异常
	 */
	@Override
	public List<FlowFieldLineageDTO> trace(AuthenticatedIdentity actor, PipelinePlanDTO plan) {
		var detail = this.flowCatalogService.detail(actor, plan.flowId(), plan.release());
		LOG.debug("回溯管道字段 flowId={} release={} outputId={} columns={}", plan.flowId(), plan.release(), plan.outputId(),
				plan.fields().size());
		try {
			FlowCompiler.validateGraph(detail.nodes());
			var graph = FlowBindings.resolve(detail.nodes(), plan.outputId())
				.stream()
				.collect(Collectors.toMap(FlowNodeDTO::id, Function.identity()));
			var output = graph.get(plan.outputId());
			if (output != null && "OUTPUT".equals(output.kind()) && detail.publishedVersion() == plan.release()) {
				var metadata = new HashMap<FlowInputDTO, Map<String, Path>>();
				var visited = new LinkedHashMap<String, Map<String, Path>>();
				var columns = visit(graph, output.id(), visited, node -> source(actor, plan, metadata, node));
				return plan.fields().stream().map(field -> {
					var path = findFieldPath(columns, field.name());
					var ordered = visited.keySet().stream().filter(path.nodes()::contains).toList();
					return new FlowFieldLineageDTO(field.name(), path.sources(), ordered, path.complete());
				}).toList();
			}
		}
		catch (BusinessException exception) {
			if (exception.status() != 422)
				throw exception;
			LOG.warn("管道版本无法完整解析 flowId={} release={} code={}", plan.flowId(), plan.release(), exception.code());
		}
		return plan.fields()
			.stream()
			.map(field -> new FlowFieldLineageDTO(field.name(), List.of(), List.of(), false))
			.toList();
	}

	/**
	 * 只解析固定输出计划中登记的输入，相同来源只查询一次。为每个来源节点复制字段映射，以免分支相互影响。
	 * @param actor 当前负责人
	 * @param plan 指定输出的部署计划
	 * @param metadata 本次请求按来源版本和表结构缓存的已授权列
	 * @param node 待解析的来源节点
	 * @return 节点选中的列及来源，计划中没有对应输入时为空
	 * @throws BusinessException 元数据服务异常
	 */
	private Map<String, Path> source(AuthenticatedIdentity actor, PipelinePlanDTO plan,
			Map<FlowInputDTO, Map<String, Path>> metadata, FlowNodeDTO node) {
		var input = plan.inputs()
			.stream()
			.filter(item -> item.sourceId().equalsIgnoreCase(node.sourceId())
					&& item.tableId().equalsIgnoreCase(node.tableId()))
			.findFirst();
		if (input.isEmpty())
			return new LinkedHashMap<>();
		var fields = metadata.computeIfAbsent(input.get(), key -> registered(actor, key));
		return hasFields(node.fields()) ? selected(fields, node.fields()) : new LinkedHashMap<>(fields);
	}

	/**
	 * 核对本地登记信息。即使结构相同，数据源版本变更也可能意味着底层连接已指向另一张表。
	 * @param actor 当前负责人
	 * @param input 发布时固定的来源、原始表和版本指纹
	 * @return 已核实的原始列，授权失效或版本不符时为空
	 * @throws BusinessException 除访问受限、记录缺失或来源冲突以外的服务异常
	 */
	private Map<String, Path> registered(AuthenticatedIdentity actor, FlowInputDTO input) {
		try {
			var raw = this.dataConnectionService.resolve(actor, input.sourceId(), input.tableId(), false);
			if (input.sourceVersion() != raw.sourceVersion() || !input.fingerprint().equals(raw.fingerprint())
					|| !input.tableId().equals(raw.tableId()) || !input.sourceId().equals(raw.sourceId())) {
				LOG.debug("字段回溯来源已变化 tableId={} expectedVersion={} actualVersion={}", input.tableId(),
						input.sourceVersion(), raw.sourceVersion());
				return Map.of();
			}
			var fields = new HashMap<String, Path>();
			for (var field : raw.fields())
				fields.put(field.name(), new Path(List.of(raw.tableId() + "." + field.name()), List.of(), true));
			return fields;
		}
		catch (BusinessException exception) {
			if (exception.status() != 403 && exception.status() != 404 && exception.status() != 409)
				throw exception;
			LOG.debug("原始表不可用于字段回溯 tableId={} code={}", input.tableId(), exception.code());
			return Map.of();
		}
	}

	/**
	 * 先处理父节点再记录当前节点。拆分端口只影响保留哪些行，因此可共享同一份字段依赖。
	 * @param graph 已校验无环并展开共享步骤的节点索引
	 * @param ref 节点标识或拆分端口引用
	 * @param visited 按依赖完成顺序保存的节点结果
	 * @param source 当前主体的来源解析函数
	 * @return 引用节点全部输出列的取值路径
	 * @throws BusinessException 元数据服务异常
	 */
	private static Map<String, Path> visit(Map<String, FlowNodeDTO> graph, String ref,
			Map<String, Map<String, Path>> visited, Function<FlowNodeDTO, Map<String, Path>> source) {
		String id = ref.split(":", 2)[0];
		if (visited.containsKey(id))
			return visited.get(id);
		var node = graph.get(id);
		var parents = node.inputs().stream().map(input -> visit(graph, input, visited, source)).toList();
		var columns = parents.isEmpty() ? source.apply(node) : project(node, parents);
		columns.replaceAll((name, path) -> path.through(id));
		visited.put(id, columns);
		return columns;
	}

	/**
	 * 按编译器的列投影规则传递血缘。关联只追溯输出列所属的一侧，合并则检查每个输入的同名字段。
	 * @param node 当前非来源节点
	 * @param parents 按画布输入顺序排列的上游列映射，至少一项
	 * @return 当前节点投影后的列映射，未知操作不沿用上游结果
	 */
	private static Map<String, Path> project(FlowNodeDTO node, List<Map<String, Path>> parents) {
		var input = parents.getFirst();
		var columns = new LinkedHashMap<>(input);
		switch (node.kind()) {
			case "OUTPUT" -> {
				if (node.mapping() != null && !node.mapping().isEmpty()) {
					columns.clear();
					for (var pair : node.mapping())
						columns.put(pair.to(), findFieldPath(input, pair.from()));
				}
			}
			case "SELECT" -> columns = selected(input, node.fields());
			case "JOIN" -> {
				if (hasFields(node.fields()))
					columns = selected(input, node.fields());
				var right = parents.getLast();
				var fields = hasFields(node.rightFields()) ? selected(right, node.rightFields()) : right;
				String prefix = node.target() == null || node.target().isBlank() ? "" : node.target();
				for (var entry : fields.entrySet())
					columns.put(prefix + entry.getKey(), entry.getValue());
			}
			case "UNION" -> {
				for (var parent : parents)
					for (var field : parent.keySet())
						columns.put(field, combine(parents.stream().map(p -> findFieldPath(p, field)).toList()));
			}
			case "AGGREGATE" -> {
				columns = selected(input, node.keys());
				columns.put(node.target(), findFieldPath(input, node.field()));
			}
			case "RENAME" -> rename(columns, node.field(), node.target());
			case "UNIT" -> columns.put(node.target(), findFieldPath(input, node.field()));
			case "CALCULATE" -> {
				var left = findFieldPath(input, node.field());
				columns.put(node.target(), node.other() == null || node.other().isBlank() ? left
						: combine(List.of(left, findFieldPath(input, node.other()))));
			}
			case "USE_LLM" -> {
				// 能证明传给模型的输入，但模型输出并非确定性的列计算。
				var arguments = new ArrayList<>(selected(input, node.fields()).values());
				arguments.add(UNKNOWN);
				columns.put(node.target(), combine(arguments));
			}
			case "TRANSFORM" -> columns = transform(columns, node.steps());
			case "FILTER", "QUALITY", "SPLIT", "DEDUP", "CAST", "DATE", "MAP", "FILL" -> {
				// 来源列未变化，条件只决定记录保留与否。
			}
			default -> columns.clear();
		}
		return columns;
	}

	/**
	 * 按转换步骤依次更新可见列，连续的聚合或透视指标使用相同的分组前输入。
	 * @param columns 当前分支独占的可变列映射
	 * @param steps 已展开的有序转换步骤
	 * @return 最后一步可见的字段与取值来源
	 */
	private static LinkedHashMap<String, Path> transform(LinkedHashMap<String, Path> columns, List<FlowStepDTO> steps) {
		for (int i = 0; i < steps.size();) {
			var first = steps.get(i++);
			switch (first.kind()) {
				case "SELECT" -> columns = selected(columns, first.fields());
				case "DROP" -> columns.keySet().removeAll(first.fields());
				case "RENAME" -> rename(columns, first.field(), first.target());
				case "DERIVE" -> columns.put(first.target(), expression(columns, first.expression()));
				case "AGGREGATE", "PIVOT" -> {
					// 连续的同类指标共用同一份分组前输入，后一个指标不能读取前一个的结果。
					var group = selected(columns, first.fields());
					int start = i - 1;
					while (i < steps.size() && first.kind().equals(steps.get(i).kind()))
						i++;
					for (var metric : steps.subList(start, i)) {
						var path = "PIVOT".equals(first.kind())
								? combine(List.of(findFieldPath(columns, first.field()),
										expression(columns, metric.expression())))
								: findFieldPath(columns, metric.field());
						group.put(metric.target(), path);
					}
					columns = group;
				}
				case "WINDOW" -> {
					var arguments = new ArrayList<>(selected(columns, first.fields()).values());
					arguments.add(findFieldPath(columns, first.field()));
					if (Set.of("SUM", "LEAD", "LAG").contains(first.operator()))
						arguments.add(expression(columns, first.expression()));
					columns.put(first.target(), combine(arguments));
				}
				case "UNPIVOT" -> {
					var path = combine(selected(columns, first.fields()).values());
					columns.keySet().removeAll(first.fields());
					columns.put(first.field(), path);
					columns.put(first.target(), path);
				}
				case "EXPLODE" -> columns.put(first.target(), findFieldPath(columns, first.field()));
				case "FILTER" -> {
					// 不改变输出字段。
				}
				default -> columns.clear();
			}
		}
		return columns;
	}

	/**
	 * 沿表达式的有序参数收集列引用，常量本身不进入血缘。
	 * @param input 当前步骤可见的列
	 * @param expression 已展开的表达式，缺失时按未知处理
	 * @return 字段引用的组合路径，纯常量表达式有确定的空来源
	 */
	private static Path expression(Map<String, Path> input, FlowExpressionDTO expression) {
		if (expression == null)
			return UNKNOWN;
		return switch (expression.op()) {
			case "COLUMN" -> findFieldPath(input, expression.value());
			case "NUMBER", "STRING", "BOOLEAN" -> new Path(List.of(), List.of(), true);
			default -> expression.args() == null || expression.args().isEmpty() ? UNKNOWN
					: combine(expression.args().stream().map(arg -> expression(input, arg)).toList());
		};
	}

	/**
	 * 判断来源或关联节点是否显式选列。
	 * @param fields 可缺省的选列列表
	 * @return 配置了至少一列时为真
	 */
	private static boolean hasFields(List<String> fields) {
		return fields != null && !fields.isEmpty();
	}

	/**
	 * 按指定列顺序投影，无法核实的字段仍保留位置。
	 * @param input 当前可见列
	 * @param fields 需要投影的列，缺省按空集合处理
	 * @return 独立的有序列映射
	 */
	private static LinkedHashMap<String, Path> selected(Map<String, Path> input, List<String> fields) {
		var result = new LinkedHashMap<String, Path>();
		if (fields != null)
			for (String field : fields) {
				String key = fieldKey(input, field);
				result.put(key, findFieldPath(input, key));
			}
		return result;
	}

	/**
	 * 精确匹配字段，兼容旧版默认右表前缀清空后仍保存的引用。
	 * @param input 当前可见列
	 * @param field 原列名
	 * @return 实际列名
	 */
	private static String fieldKey(Map<String, Path> input, String field) {
		if (input.containsKey(field) || field == null || !field.startsWith("r_") || field.length() == 2)
			return field;
		String fallback = field.substring(2);
		return input.containsKey(fallback) ? fallback : field;
	}

	/**
	 * 按编译器使用的精确列名查找血缘。
	 * @param input 当前可见列
	 * @param field 原列名
	 * @return 已记录的取值路径，列缺失时返回不完整路径
	 */
	private static Path findFieldPath(Map<String, Path> input, String field) {
		return input.getOrDefault(fieldKey(input, field), UNKNOWN);
	}

	/**
	 * 在当前分支替换列名，保留原列的依赖。
	 * @param columns 当前分支的可变列映射
	 * @param from 上游列名
	 * @param to 重命名后的列名
	 */
	private static void rename(Map<String, Path> columns, String from, String to) {
		var path = findFieldPath(columns, from);
		columns.remove(from);
		columns.put(to, path);
	}

	/**
	 * 按首次出现的顺序合并依赖，部分来源未知时保留已核实的部分。
	 * @param paths 计算同一列所需的有序路径
	 * @return 去重后的取值路径，仅当所有分支完整时才标为完整
	 */
	private static Path combine(Collection<Path> paths) {
		var sources = new LinkedHashSet<String>();
		var nodes = new LinkedHashSet<String>();
		boolean complete = true;
		for (var path : paths) {
			sources.addAll(path.sources());
			nodes.addAll(path.nodes());
			complete &= path.complete();
		}
		return new Path(List.copyOf(sources), List.copyOf(nodes), complete);
	}

	/**
	 * 中间列的值依赖。
	 *
	 * @param sources 已核实的原始表和字段
	 * @param nodes 参与计算的节点标识，最终结果按全图依赖顺序排列
	 * @param complete 所有取值分支是否均可核实
	 * @author 乌草坡
	 * @since 0.1.0
	 */
	private record Path(List<String> sources, List<String> nodes, boolean complete) {

		/**
		 * 复制节点序列后追加当前节点，避免改写其他分支共享的路径。
		 * @param node 当前画布节点标识
		 * @return 包含当前节点的新路径
		 */
		Path through(String node) {
			var ids = new ArrayList<>(nodes);
			ids.add(node);
			return new Path(sources, ids, complete);
		}

	}

}
