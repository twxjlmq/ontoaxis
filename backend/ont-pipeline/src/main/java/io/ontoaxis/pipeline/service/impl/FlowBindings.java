package io.ontoaxis.pipeline.service.impl;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.pipeline.dto.FlowExpressionDTO;
import io.ontoaxis.pipeline.dto.FlowNodeDTO;
import io.ontoaxis.pipeline.dto.FlowParameterDTO;
import io.ontoaxis.pipeline.dto.FlowStepDTO;

/**
 * 在单次编译内解析图内引用。仅向编译器提供展开后的步骤，原图保留命名参数和共享关系。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
final class FlowBindings {

	private static final Pattern NAME = Pattern.compile("[\\p{L}\\p{N}_]{1,64}");

	private final Map<String, FlowParameterDTO> parameters = new HashMap<>();

	private final Map<String, FlowNodeDTO> paths = new HashMap<>();

	private int remaining = 2048;

	/**
	 * 初始化全图可见的参数和转换路径。
	 * @param nodes 同一图版本中的全部节点
	 */
	private FlowBindings(List<FlowNodeDTO> nodes) {
		for (var node : nodes) {
			if ("TRANSFORM".equals(node.kind()) && node.steps() != null)
				paths.put(node.id(), node);
			if (node.parameters() == null)
				continue;
			for (var p : node.parameters()) {
				if (!NAME.matcher(p.name()).matches() || !Set.of("NUMBER", "BOOLEAN", "STRING").contains(p.type())
						|| parameters.putIfAbsent(p.name(), p) != null)
					throw invalid("参数名称重复、格式或类型不合法");
				if ("BOOLEAN".equals(p.type()) && !Set.of("true", "false").contains(p.value())
						|| "NUMBER".equals(p.type()) && !validNumber(p.value()))
					throw invalid("请检查参数类型和值");
			}
		}
	}

	/**
	 * @param value 界面输入的数字文本
	 * @return 能否作为有限十进制数绑定
	 */
	private static boolean validNumber(String value) {
		try {
			return Double.isFinite(Double.parseDouble(value))
					&& value.matches("-?[0-9]+(?:\\.[0-9]+)?(?:[eE][+-]?[0-9]+)?");
		}
		catch (NumberFormatException ex) {
			return false;
		}
	}

	/**
	 * 不要求草稿的引用完整，但持久化前限制输入树的深度与总量。
	 * @param nodes 待保存的节点
	 */
	static void checkSize(List<FlowNodeDTO> nodes) {
		int count = 0;
		for (var node : nodes) {
			if (node.steps() == null)
				continue;
			for (var step : node.steps()) {
				count += 1 + size(step.expression(), 1);
				if (count > 2048)
					throw invalid("请减少管道步骤或表达式数量");
			}
		}
	}

	/**
	 * @param expression 可缺省的步骤表达式
	 * @param depth 当前层次，从 1 开始
	 * @return 原始树的表达式项数
	 */
	private static int size(FlowExpressionDTO expression, int depth) {
		if (expression == null)
			return 0;
		if (depth > 10)
			throw invalid("表达式最多嵌套 10 层");
		int total = 1;
		if (expression.args() != null)
			for (var child : expression.args())
				total += size(child, depth + 1);
		return total;
	}

	/**
	 * @param nodes 当前版本的完整图
	 * @return 展开所有命名引用的规则，用于部署和固定版本执行
	 */
	static List<FlowNodeDTO> resolve(List<FlowNodeDTO> nodes) {
		return resolve(nodes, null);
	}

	/**
	 * 预览只展开目标的上游。正在修改的列可能被下游引用，不能因此阻止查看当前步骤。
	 * @param nodes 图内全部参数和共享逻辑的来源
	 * @param target 预览节点或拆分端口，空值表示整图
	 * @return 保持原节点顺序的编译输入
	 */
	static List<FlowNodeDTO> resolve(List<FlowNodeDTO> nodes, String target) {
		FlowBindings bindings = new FlowBindings(nodes);
		Set<String> required = new HashSet<>();
		boolean all = target == null || target.isBlank();
		if (!all) {
			Map<String, FlowNodeDTO> index = new HashMap<>();
			for (var node : nodes)
				index.put(node.id(), node);
			collectInputs(index, target, required);
		}
		return nodes.stream().map(node -> {
			if (node.steps() == null || (!all && !required.contains(node.id())))
				return node;
			List<FlowStepDTO> steps = new ArrayList<>();
			bindings.expand(node, steps, 1);
			return node.withSteps(List.copyOf(steps));
		}).toList();
	}

	/**
	 * @param index 按标识索引的节点
	 * @param target 可能包含分支后缀的节点引用
	 * @param required 累积访问到的节点，缺失和循环引用统一由编译器诊断
	 */
	private static void collectInputs(Map<String, FlowNodeDTO> index, String target, Set<String> required) {
		String id = target.split(":", 2)[0];
		var node = index.get(id);
		if (node != null && required.add(id))
			node.inputs().forEach(input -> collectInputs(index, input, required));
	}

	/**
	 * @param node 路径定义所在节点
	 * @param result 供引用方顺序执行的步骤
	 * @param depth 路径引用层数
	 */
	private void expand(FlowNodeDTO node, List<FlowStepDTO> result, int depth) {
		if (depth > 10)
			throw invalid("转换路径循环引用或超过 10 层");
		for (var step : node.steps()) {
			if (--remaining < 0 || result.size() >= 32)
				throw invalid("复用后每个节点最多 32 步，请减少引用");
			if ("REUSE".equals(step.kind())) {
				var path = paths.get(step.field());
				if (path == null || path.steps().isEmpty())
					throw invalid("复用的转换路径不存在或为空");
				expand(path, result, depth + 1);
			}
			else {
				result.add(new FlowStepDTO(step.kind(), step.target(), resolveExpression(step.expression(), 1),
						step.fields(), step.operator(), step.field()));
			}
		}
	}

	/**
	 * @param expr 当前项，未使用表达式时可为空
	 * @param depth 含跨节点引用的递归层数
	 * @return 替换参数后的表达式，未配置时返回空
	 */
	private FlowExpressionDTO resolveExpression(FlowExpressionDTO expr, int depth) {
		if (expr == null)
			return null;
		if (--remaining < 0 || depth > 10)
			throw invalid("表达式循环引用、超过 10 层或展开后过大");
		if (("PARAMETER".equals(expr.op()) || "REUSE".equals(expr.op())) && expr.args() != null
				&& !expr.args().isEmpty())
			throw invalid("参数和共享表达式引用不能附带额外输入");
		if ("PARAMETER".equals(expr.op())) {
			var param = parameters.get(expr.value());
			if (param == null)
				throw invalid("引用了未定义的管道参数");
			return new FlowExpressionDTO(param.type(), param.value(), List.of());
		}
		if ("REUSE".equals(expr.op())) {
			String[] key = expr.value() == null ? new String[0] : expr.value().split(":", 2);
			var path = key.length == 2 ? paths.get(key[0]) : null;
			if (path == null)
				throw invalid("找不到共享表达式所在的节点");
			var matches = path.steps()
				.stream()
				.filter(s -> "DERIVE".equals(s.kind()) && key[1].equals(s.target()))
				.toList();
			if (matches.size() != 1 || matches.getFirst().expression() == null)
				throw invalid("共享列缺失或不唯一");
			return resolveExpression(matches.getFirst().expression(), depth + 1);
		}
		if (expr.args() == null || expr.args().isEmpty())
			return expr;
		return new FlowExpressionDTO(expr.op(), expr.value(),
				expr.args().stream().map(e -> resolveExpression(e, depth + 1)).toList());
	}

	/**
	 * @param message 面向编辑者的配置提示
	 * @return 预览与部署共用的业务异常
	 */
	private static BusinessException invalid(String message) {
		return new BusinessException(422, "INVALID_FLOW", message);
	}

}
