package io.ontoaxis.pipeline.compiler;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.llm.service.TextModelGateway;
import io.ontoaxis.dataconnection.dto.RawInputDTO;
import io.ontoaxis.pipeline.dto.FlowFieldDTO;
import io.ontoaxis.pipeline.dto.FlowLlmDTO;
import io.ontoaxis.pipeline.dto.FlowMappingDTO;
import io.ontoaxis.pipeline.dto.FlowNodeDTO;
import io.ontoaxis.pipeline.dto.FlowStepDTO;

import static io.ontoaxis.pipeline.compiler.RuleSql.choice;
import static io.ontoaxis.pipeline.compiler.RuleSql.columns;
import static io.ontoaxis.pipeline.compiler.RuleSql.invalid;
import static io.ontoaxis.pipeline.compiler.RuleSql.quote;

/**
 * 将目标节点的依赖按拓扑顺序编译为引用前序公共表表达式的 Trino 查询。
 * <p>
 * 每个输出使用独立实例收集参数、来源及质量检查。数据源路径由接入模块解析， 查询名称在本次编译内生成。编译失败时丢弃实例，避免复用不完整的查询状态。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public final class FlowCompiler {

	private static final int MAX_SOURCES = 16;

	private static final int MAX_SOURCE_SCANS = 16;

	private final Function<FlowNodeDTO, RawInputDTO> resolver;

	private final Map<String, FlowNodeDTO> nodes = new HashMap<>();

	private final Map<String, Step> steps = new HashMap<>();

	private final Set<String> visiting = new HashSet<>();

	private final Set<String> reached = new HashSet<>();

	private final Map<String, Integer> sourceCounts = new HashMap<>();

	private final List<String> clauses = new ArrayList<>();

	private final List<String> parameters = new ArrayList<>();

	private final List<RawInputDTO> inputs = new ArrayList<>();

	private final List<CompiledFlow.Gate> gates = new ArrayList<>();

	private List<FlowFieldDTO> before = List.of();

	private boolean filter;

	private final TextModelGateway models;

	private ModelProjection inference;

	private String preview;

	private int clauseCharacters;

	/**
	 * 建立单个输出或预览节点的编译上下文。
	 * @param resolver 根据负责人和执行方式解析当前原始表
	 */
	public FlowCompiler(Function<FlowNodeDTO, RawInputDTO> resolver) {
		this(resolver, null);
	}

	/**
	 * @param resolver 经过访问控制的原始表解析器
	 * @param models 可选模型网关，不可用时拒绝模型节点
	 */
	public FlowCompiler(Function<FlowNodeDTO, RawInputDTO> resolver, TextModelGateway models) {
		this.models = models;
		this.resolver = resolver;
	}

	/**
	 * 校验所有输出的依赖闭包。部署逐个编译输出时不能将其他输出视为孤立分支。
	 * @param graph 待部署规则
	 * @throws BusinessException 图结构、来源数或输出数不符合要求
	 */
	public static void validateGraph(List<FlowNodeDTO> graph) {
		if (graph == null || graph.isEmpty() || graph.size() > 32)
			throw invalid("请配置 1 至 32 个节点");
		Map<String, FlowNodeDTO> index = new HashMap<>();
		List<String> outputs = new ArrayList<>();
		for (FlowNodeDTO node : graph) {
			if (index.putIfAbsent(node.id(), node) != null)
				throw invalid("节点标识重复");
			if ("OUTPUT".equals(node.kind()))
				outputs.add(node.id());
		}
		if (graph.stream().filter(node -> "SOURCE".equals(node.kind())).count() > MAX_SOURCES)
			throw invalid("整张管道最多 " + MAX_SOURCES + " 个来源节点");
		if (outputs.isEmpty() || outputs.size() > 4)
			throw invalid("请配置 1 至 4 个输出节点");
		Set<String> visited = new HashSet<>();
		for (String output : outputs)
			checkPath(index, output, visited, new HashSet<>());
		if (visited.size() != graph.size())
			throw invalid("存在未连接到输出的节点，请检查孤立分支或循环");
	}

	/**
	 * 深度优先检查目标的输入链路，跨输出复用已完成的校验结果。
	 * @param index 当前图的节点索引
	 * @param ref 目标节点标识或拆分端口引用
	 * @param visited 已完整校验的节点标识集合
	 * @param stack 当前递归路径上的节点标识集合
	 */
	private static void checkPath(Map<String, FlowNodeDTO> index, String ref, Set<String> visited, Set<String> stack) {
		FlowNodeDTO node = resolveNodeReference(index, ref);
		if (!stack.isEmpty() && "OUTPUT".equals(node.kind()))
			throw invalid("输出节点不能有下游");
		if (visited.contains(node.id()))
			return;
		if (!stack.add(node.id()))
			throw invalid("节点 " + node.id() + " 存在循环依赖");
		checkInputs(node);
		for (String input : node.inputs())
			checkPath(index, input, visited, stack);
		stack.remove(node.id());
		visited.add(node.id());
	}

	/**
	 * 解析输入引用并校验拆分端口。
	 * @param index 节点标识到规则的映射
	 * @param ref 节点标识，可附带真或假分支后缀
	 * @return 端口所属的节点
	 */
	private static FlowNodeDTO resolveNodeReference(Map<String, FlowNodeDTO> index, String ref) {
		int port = ref.indexOf(':');
		FlowNodeDTO node = index.get(port < 0 ? ref : ref.substring(0, port));
		if (node == null)
			throw invalid("输入节点不存在");
		if (port >= 0 && (!"SPLIT".equals(node.kind()) || !Set.of(":true", ":false").contains(ref.substring(port))))
			throw invalid("节点 " + node.id() + " 的输出端口不存在");
		return node;
	}

	/**
	 * 核对节点所需的输入数量，合并允许二至四个输入。
	 * @param node 待检查的节点
	 */
	private static void checkInputs(FlowNodeDTO node) {
		int count = switch (node.kind()) {
			case "SOURCE" -> 0;
			case "JOIN" -> 2;
			case "UNION" -> {
				if (node.inputs().size() < 2 || node.inputs().size() > 4)
					throw invalid("节点 " + node.id() + " 需要 2 至 4 个合并输入");
				yield node.inputs().size();
			}
			default -> 1;
		};
		if (node.inputs().size() != count)
			throw invalid("节点 " + node.id() + " 需要 " + count + " 个输入");
	}

	/**
	 * 编译指定输出的依赖，忽略其他输出独有的节点。
	 * @param graph 经过整图校验的图
	 * @param outputId 当前目标输出
	 * @return 该输出涉及的来源、绑定及查询
	 * @throws BusinessException 输出不存在或编译失败
	 */
	public CompiledFlow compileOutput(List<FlowNodeDTO> graph, String outputId) {
		if (graph.stream().noneMatch(n -> n.id().equals(outputId) && "OUTPUT".equals(n.kind())))
			throw invalid("输出节点不存在");
		return compile(graph, outputId, false);
	}

	/**
	 * 编译节点的依赖查询，缺省目标时沿用单输出图的完整性校验。
	 * @param graph 规则和端口顺序
	 * @param nodeId 目标节点或拆分端口，空值要求整图只有一个输出
	 * @param compare 预览时是否为支持逐行对照的节点保留输入列
	 * @return 显式列、绑定参数及规则依赖
	 * @throws BusinessException 节点校验失败或查询超过资源限制
	 */
	public CompiledFlow compile(List<FlowNodeDTO> graph, String nodeId, boolean compare) {
		if (graph == null || graph.isEmpty() || graph.size() > 32)
			throw invalid("请配置 1 至 32 个节点");
		List<FlowNodeDTO> outputs = new ArrayList<>();
		for (FlowNodeDTO node : graph) {
			if (this.nodes.putIfAbsent(node.id(), node) != null)
				throw invalid("节点标识重复");
			if ("OUTPUT".equals(node.kind()))
				outputs.add(node);
		}
		boolean full = nodeId == null || nodeId.isBlank();
		if (full && outputs.size() != 1)
			throw invalid("需且仅需一个输出节点");
		String id = full ? outputs.getFirst().id() : nodeId;
		this.preview = compare ? id : null;
		Step end = visit(id);
		if (full && this.reached.size() != graph.size())
			throw invalid("存在未连接到输出的节点，请检查孤立分支或循环");
		String fragment = String.join(",\n", this.clauses);
		String select = columns(end.fields);
		String output = " FROM " + end.name;
		String prefix = "WITH " + fragment + "\nSELECT " + select;
		StringBuilder extra = new StringBuilder();
		extra.append(modelColumns());
		for (int i = 0; i < this.before.size(); i++)
			extra.append(", __oa_before").append(i);
		if (this.filter)
			extra.append(", __oa_keep");
		for (int i = 0; i < this.gates.size(); i++) {
			extra.append(", __oa_bad")
				.append(i)
				.append(", count_if(__oa_bad")
				.append(i)
				.append(") OVER () AS __oa_hits")
				.append(i);
		}
		if (prefix.length() > 110000 || this.parameters.size() > 500)
			throw invalid("查询或参数超过上限，请拆分管道");
		String sql = prefix + output + (this.filter ? " WHERE __oa_keep" : "");
		return new CompiledFlow(end.fields, sql, prefix + extra + output, List.copyOf(this.parameters),
				List.copyOf(this.inputs), this.before, List.copyOf(this.gates), this.filter, this.inference);
	}

	/**
	 * 先编译上游再生成本节点查询，按端口缓存结果并累计展开后的来源读取次数。
	 * @param id 节点或拆分端口引用
	 * @return 可供下游引用的查询步骤
	 */
	private Step visit(String id) {
		if (this.steps.containsKey(id))
			return this.steps.get(id);
		FlowNodeDTO node = resolveNodeReference(this.nodes, id);
		this.reached.add(node.id());
		if (!this.visiting.add(node.id()))
			throw invalid("节点 " + node.id() + " 存在循环依赖");
		checkInputs(node);
		List<Step> parents = node.inputs().stream().map(this::visit).toList();
		// Trino 会内联 CTE。重复引用同一上游也要计入扫描预算，防止分支指数展开。
		int scans = parents.isEmpty() ? 1 : node.inputs().stream().mapToInt(this.sourceCounts::get).sum();
		if (scans > MAX_SOURCE_SCANS)
			throw invalid("节点 " + id + " 展开的来源读取次数超过 " + MAX_SOURCE_SCANS + " 次");
		this.sourceCounts.put(id, scans);
		try {
			Step result = compileNode(node, parents, id);
			validateFields(result.fields);
			this.visiting.remove(node.id());
			this.steps.put(id, result);
			return result;
		}
		catch (BusinessException ex) {
			if (!"INVALID_FLOW".equals(ex.code()))
				throw ex;
			throw invalid("节点 " + id + " · " + ex.getMessage());
		}
	}

	/**
	 * 检查各步可见字段的数量、保留前缀和忽略大小写后的唯一性。
	 * @param fields 本步的输出字段
	 */
	private static void validateFields(List<FlowFieldDTO> fields) {
		if (fields.isEmpty() || fields.size() > 50)
			throw invalid("输出需包含 1 至 50 个字段");
		Set<String> names = new HashSet<>();
		for (FlowFieldDTO f : fields) {
			String name = f.name().toLowerCase(Locale.ROOT);
			if (name.startsWith("__oa_") || !names.add(name))
				throw invalid("字段名重复或使用内部保留前缀");
		}
	}

	/**
	 * @return 仅随内部读取传递的列，不出现在结果结构中
	 */
	private String modelColumns() {
		if (this.inference == null)
			return "";
		StringBuilder cols = new StringBuilder();
		for (int i = 0; i < this.inference.inputs().size(); i++)
			cols.append(", __oa_llm").append(i);
		return cols.toString();
	}

	/**
	 * 在查询中保留结果列的位置和类型。模型调用发生在取数之后，指令和响应均不拼入 SQL。
	 * @param node 模型配置
	 * @param input 已编译的上游
	 * @param rules 校验列名和别名
	 * @return 追加文本结果列的步骤
	 */
	private Step model(FlowNodeDTO node, Step input, RuleSql rules) {
		FlowLlmDTO config = node.llm();
		if (this.models == null || config == null || config.prompt() == null || config.prompt().isBlank()
				|| config.prompt().length() > 4000)
			throw invalid("请配置可用的模型和提示词");
		List<FlowFieldDTO> selected = rules.select(node.fields(), false);
		if (selected.size() > 10)
			throw invalid("模型输入最多选择 10 个字段");
		String name = rules.alias(node.target());
		List<FlowFieldDTO> fields = new ArrayList<>(input.fields);
		fields.add(new FlowFieldDTO(name, "varchar", node.id() + " · Use LLM"));
		validateFields(fields);
		this.inference = new ModelProjection(List.copyOf(node.fields()), List.of(name),
				this.models.open(config.providerId(), config.version(), config.model(), config.prompt()));
		StringBuilder projection = new StringBuilder(columns(input.fields)).append(", CAST(NULL AS VARCHAR) AS ")
			.append(quote(name))
			.append(" /* Use LLM */");
		for (int i = 0; i < selected.size(); i++)
			projection.append(", ").append(quote(selected.get(i).name())).append(" AS __oa_llm").append(i);
		return appendQueryStep(fields, projection.toString(), " FROM " + input.name);
	}

	/**
	 * 按节点类型生成投影和条件。质量检查的内部标记只能传递给后续检查或输出。
	 * @param node 待编译节点
	 * @param parents 按输入位置排序的上游结果，来源节点为空列表
	 * @param ref 当前输出引用，拆分节点据此选择分支
	 * @return 当前节点生成的查询步骤
	 */
	private Step compileNode(FlowNodeDTO node, List<Step> parents, String ref) {
		if (parents.isEmpty())
			return source(node);
		Step input = parents.getFirst();
		RuleSql rules = new RuleSql(node, input.fields, this.parameters);
		List<FlowFieldDTO> output = new ArrayList<>();
		String projection = columns(input.fields);
		String tail = " FROM " + input.name;
		String kind = node.kind();
		if (this.inference != null && !"OUTPUT".equals(kind))
			throw invalid("Use LLM 后仅支持连接输出，请将其他处理放在模型前");
		if (!this.gates.isEmpty() && !"QUALITY".equals(kind) && !"OUTPUT".equals(kind))
			throw invalid("请将质量检查放在输出前");
		if ("USE_LLM".equals(kind))
			return model(node, input, rules);
		if ("OUTPUT".equals(kind) || "QUALITY".equals(kind)) {
			if ("OUTPUT".equals(kind) && node.mapping() != null && !node.mapping().isEmpty())
				projection = rules.projectOutput(output);
			else
				output.addAll(input.fields);
			if (this.inference != null) {
				if (node.mapping() != null && !node.mapping().isEmpty()) {
					String target = this.inference.targets().getFirst();
					List<String> names = node.mapping()
						.stream()
						.filter(pair -> target.equals(pair.from()))
						.map(FlowMappingDTO::to)
						.toList();
					this.inference = new ModelProjection(this.inference.inputs(), names, this.inference.generate());
				}
				projection += modelColumns();
			}
			for (int i = 0; i < this.gates.size(); i++)
				projection += ", __oa_bad" + i;
			if ("QUALITY".equals(kind)) {
				if (this.gates.size() >= 4)
					throw invalid("最多四条质量门禁");
				String col = quote(rules.find(node.field()).name());
				String expression = "REQUIRED".equals(choice(node.operator(), "REQUIRED", "UNIQUE")) ? col + " IS NULL"
						: "count(*) OVER (PARTITION BY " + col + ") > 1";
				projection += ", " + expression + " AS __oa_bad" + this.gates.size();
				this.gates.add(new CompiledFlow.Gate(node.id(), choice(node.value(), "WARN", "ISOLATE", "REJECT")));
			}
			return appendQueryStep(output, projection, tail);
		}
		if ("UNION".equals(kind))
			return union(parents);
		if ("TRANSFORM".equals(kind))
			return transform(node, input);
		if ("SPLIT".equals(kind)) {
			if (node.steps() == null || node.steps().size() != 1 || !"FILTER".equals(node.steps().getFirst().kind()))
				throw invalid("拆分需要一个条件");
			String condition = new ExpressionSql(rules).compile(node.steps().getFirst().expression()).condition();
			if (ref.endsWith(":false"))
				condition = "NOT coalesce(" + condition + ", false)";
			return appendQueryStep(input.fields, projection, tail + " WHERE " + condition);
		}
		if ("JOIN".equals(kind))
			return join(node, input, parents.getLast(), rules);
		if ("AGGREGATE".equals(kind))
			return aggregate(node, input, rules);
		if ("DEDUP".equals(kind)) {
			String keys = columns(rules.select(node.keys(), false));
			String order = quote(rules.find(node.field()).name()) + " " + choice(node.operator(), "ASC", "DESC");
			String orderBy = order + " NULLS LAST, " + projection;
			String rank = "row_number() OVER (PARTITION BY " + keys + " ORDER BY " + orderBy + ") AS __oa_rank";
			return appendQueryStep(input.fields, projection,
					" FROM (SELECT " + projection + ", " + rank + tail + ") ranked WHERE __oa_rank=1");
		}
		boolean compare = node.id().equals(this.preview);
		switch (kind) {
			case "SELECT" -> {
				output.addAll(rules.select(node.fields(), false));
				projection = columns(output);
			}
			case "FILTER" -> {
				output.addAll(input.fields);
				String condition = rules.filter(node.operator(), rules.find(node.field()), node.value());
				if (compare) {
					projection += ", (" + condition + ") AS __oa_keep";
					this.filter = true;
				}
				else
					tail += " WHERE " + condition;
			}
			default -> projection = rules.project(output);
		}
		if (compare) {
			this.before = input.fields;
			for (int i = 0; i < this.before.size(); i++)
				projection += ", " + quote(this.before.get(i).name()) + " AS __oa_before" + i;
		}
		return appendQueryStep(output, projection, tail);
	}

	/**
	 * 解析原始表并按已核验的字段顺序生成来源投影。
	 * @param node 带有数据源和原始表标识的输入节点
	 * @return 当前来源的可见列与查询步骤
	 */
	private Step source(FlowNodeDTO node) {
		if (node.sourceId() == null || node.tableId() == null)
			throw invalid("请选择原始表");
		if (this.inputs.size() >= MAX_SOURCES)
			throw invalid("最多 " + MAX_SOURCES + " 个来源");
		RawInputDTO source = this.resolver.apply(node);
		this.inputs.add(source);
		List<FlowFieldDTO> fields = source.fields()
			.stream()
			.map(f -> new FlowFieldDTO(f.name(), f.type(), source.tableId() + "." + f.name()))
			.toList();
		if (node.fields() != null && !node.fields().isEmpty())
			fields = new RuleSql(node, fields, this.parameters).select(node.fields(), false);
		if (fields.size() > 50)
			throw invalid("请先选择不超过 50 个需要的字段");
		return appendQueryStep(fields, columns(fields), " FROM " + source.relation());
	}

	/**
	 * 按步骤生成公共表表达式，后续步骤可引用先前生成的列。 连续聚合或透视共用一个分组，单步过滤预览保留命中标记。
	 * @param node 转换节点及其有序步骤
	 * @param input 转换路径的初始输入
	 * @return 最后一步的列结构和查询标识
	 */
	private Step transform(FlowNodeDTO node, Step input) {
		List<FlowStepDTO> path = node.steps();
		if (path == null || path.isEmpty() || path.size() > 32)
			throw invalid("请配置 1 至 32 个转换步骤");
		// 单个过滤步骤保留所有样例及命中标记。中间过滤会改变后续窗口和聚合的输入范围，不能延迟到末尾。
		boolean filterPreview = node.id().equals(this.preview) && path.size() == 1
				&& "FILTER".equals(path.getFirst().kind());
		boolean compare = filterPreview
				|| node.id().equals(this.preview) && path.stream().allMatch(TransformSql::preservesRows);
		if (compare)
			this.before = input.fields;
		Step current = input;
		for (int i = 0; i < path.size();) {
			int end = i + 1;
			String kind = path.get(i).kind();
			if ("AGGREGATE".equals(kind) || "PIVOT".equals(kind))
				while (end < path.size() && kind.equals(path.get(end).kind()))
					end++;
			try {
				TransformSql transform = new TransformSql(node, current.fields, this.parameters);
				TransformSql.Query query;
				if (filterPreview) {
					var rules = new RuleSql(node, current.fields, this.parameters);
					String condition = new ExpressionSql(rules).compile(path.getFirst().expression()).condition();
					this.filter = true;
					query = new TransformSql.Query(current.fields,
							columns(current.fields) + ", (" + condition + ") AS __oa_keep", " FROM " + current.name);
				}
				else
					query = transform.compile(path.subList(i, end), current.name);
				validateFields(query.fields());
				String projection = query.projection();
				if (compare) {
					for (int col = 0; col < this.before.size(); col++) {
						String alias = "__oa_before" + col;
						projection += ", " + (i == 0 ? quote(this.before.get(col).name()) + " AS " : "") + alias;
					}
				}
				current = appendQueryStep(query.fields(), projection, query.tail());
			}
			catch (BusinessException ex) {
				throw invalid("步骤 " + (i + 1) + " · " + ex.getMessage());
			}
			i = end;
		}
		return current;
	}

	/**
	 * 按首个输入的列名及顺序对齐全部输入，保留重复行。
	 * @param parents 按选择顺序排列的输入列表
	 * @return 合并后的查询步骤
	 * @throws io.ontoaxis.core.exception.BusinessException 输入的字段集合或对应类型不一致
	 */
	private Step union(List<Step> parents) {
		List<FlowFieldDTO> fields = parents.getFirst().fields;
		String projection = columns(fields);
		List<String> inputs = new ArrayList<>();
		for (Step parent : parents) {
			Map<String, String> actual = parent.fields.stream()
				.collect(Collectors.toMap(FlowFieldDTO::name, FlowFieldDTO::type));
			List<String> mismatches = new ArrayList<>();
			for (FlowFieldDTO expected : fields) {
				String type = actual.remove(expected.name());
				if (type == null)
					mismatches.add("缺少 " + expected.name());
				else if (!expected.type().equalsIgnoreCase(type))
					mismatches.add(expected.name() + " 类型不一致");
			}
			if (!actual.isEmpty())
				mismatches.add("多出 " + String.join(", ", actual.keySet()));
			if (!mismatches.isEmpty())
				throw invalid("合并输入 " + (inputs.size() + 1) + " · " + String.join("，", mismatches));
			inputs.add(projection + " FROM " + parent.name);
		}
		return appendQueryStep(fields, String.join(" UNION ALL SELECT ", inputs), "");
	}

	/**
	 * 校验关联键并应用两侧列选择。
	 * @param node 关联方式、键对、列和右侧前缀（留空时不添加前缀）
	 * @param left 左侧查询
	 * @param right 右侧查询
	 * @param rules 左侧字段解析和名称校验规则
	 * @return 按左右列顺序输出的关联查询
	 */
	private Step join(FlowNodeDTO node, Step left, Step right, RuleSql rules) {
		RuleSql rightRules = new RuleSql(node, right.fields, this.parameters);
		List<FlowMappingDTO> pairs = node.mapping();
		if (pairs == null || pairs.isEmpty())
			throw invalid("请至少配置一组关联条件");
		if (pairs.size() > 10 || new HashSet<>(pairs).size() != pairs.size())
			throw invalid("关联条件不能重复，最多 10 组");
		List<String> conditions = new ArrayList<>();
		for (FlowMappingDTO pair : pairs) {
			FlowFieldDTO a = rules.find(pair.from());
			FlowFieldDTO b = rightRules.find(pair.to());
			if (!a.type().equalsIgnoreCase(b.type()))
				throw invalid("关联字段类型须一致");
			conditions.add("l." + quote(a.name()) + " = r." + quote(b.name()));
		}
		String prefix = node.target() == null || node.target().isBlank() ? "" : rules.alias(node.target());
		List<FlowFieldDTO> fields = new ArrayList<>(
				node.fields() == null || node.fields().isEmpty() ? left.fields : rules.select(node.fields(), false));
		String projection = fields.stream().map(f -> "l." + quote(f.name())).collect(Collectors.joining(", "));
		List<FlowFieldDTO> selected = node.rightFields() == null || node.rightFields().isEmpty() ? right.fields
				: rightRules.select(node.rightFields(), false);
		for (FlowFieldDTO f : selected) {
			String name = prefix + f.name();
			if (name.length() > 128)
				throw invalid("右表输出列名过长");
			fields.add(new FlowFieldDTO(name, f.type(), f.origin()));
			projection += ", r." + quote(f.name()) + " AS " + quote(name);
		}
		return appendQueryStep(fields, projection,
				" FROM " + left.name + " l " + choice(node.operator(), "INNER", "LEFT", "RIGHT", "FULL") + " JOIN "
						+ right.name + " r ON " + String.join(" AND ", conditions));
	}

	/**
	 * 使用与转换路径相同的指标规则编译独立聚合节点。
	 * @param node 分组键与单个聚合指标
	 * @param input 上游查询
	 * @param rules 本次输入的字段与名称校验规则
	 * @return 分组后的指标查询
	 */
	private Step aggregate(FlowNodeDTO node, Step input, RuleSql rules) {
		List<FlowFieldDTO> fields = new ArrayList<>(rules.select(node.keys(), true));
		FlowFieldDTO field = rules.find(node.field());
		String op = choice(node.operator(), "MIN", "MAX", "COUNT", "SUM", "AVG");
		ExpressionSql.Value metric = TransformSql.metric(op, field);
		String keys = columns(fields);
		String target = rules.alias(node.target());
		fields.add(new FlowFieldDTO(target, metric.type(), field.origin() + " → " + node.id()));
		return appendQueryStep(fields, (keys.isEmpty() ? "" : keys + ", ") + metric.sql() + " AS " + quote(target),
				" FROM " + input.name + (keys.isEmpty() ? "" : " GROUP BY " + keys));
	}

	/**
	 * 检查累计查询长度和参数数量，再为本步分配公共表表达式名称。
	 * @param fields 下游可见列
	 * @param projection 本次的显式投影
	 * @param tail 来源和约束子句，合并查询可传空串
	 * @return 新查询名称与可见列快照
	 */
	private Step appendQueryStep(List<FlowFieldDTO> fields, String projection, String tail) {
		this.clauseCharacters += projection.length() + tail.length();
		if (this.clauseCharacters > 110000 || this.parameters.size() > 500)
			throw invalid("查询或参数超过上限，请拆分管道");
		String name = "q" + this.clauses.size();
		this.clauses.add(name + " AS (SELECT " + projection + tail + ")");
		return new Step(name, List.copyOf(fields));
	}

	/**
	 * 记录一个已生成的公共表表达式。
	 *
	 * @param name 编译器分配的查询名
	 * @param fields 该查询的有序可见列
	 * @author 乌草坡
	 * @since 0.1.0
	 */
	private record Step(String name, List<FlowFieldDTO> fields) {
	}

}
