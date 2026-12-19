package io.ontoaxis.workshop.service.impl;

import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.util.SafeLogger;
import io.ontoaxis.workshop.dto.WorkshopAnalysisDTO;
import io.ontoaxis.workshop.dto.WorkshopButtonDTO;
import io.ontoaxis.workshop.dto.WorkshopControlDTO;
import io.ontoaxis.workshop.dto.WorkshopDefinitionDTO;
import io.ontoaxis.workshop.dto.WorkshopEventDTO;
import io.ontoaxis.workshop.dto.WorkshopLayerDTO;
import io.ontoaxis.workshop.dto.WorkshopLayoutDTO;
import io.ontoaxis.workshop.dto.WorkshopPageDTO;
import io.ontoaxis.workshop.dto.WorkshopSectionDTO;
import io.ontoaxis.workshop.dto.WorkshopSeriesDTO;
import io.ontoaxis.workshop.dto.WorkshopTransformDTO;
import io.ontoaxis.workshop.dto.WorkshopVariableDTO;
import io.ontoaxis.workshop.dto.WorkshopWidgetDTO;

/**
 * 单次保存或发布期间的引用校验。先收集全应用的标识，再检查跨页事件和变量依赖。 只检查定义，不执行事件或读取业务数据。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
final class WorkshopInteractionValidator {

	private static final SafeLogger LOG = SafeLogger.getLogger(WorkshopInteractionValidator.class);

	private final WorkshopDefinitionDTO definition;

	private final Map<String, WorkshopVariableDTO> variables = new HashMap<>();

	private final Map<String, WorkshopSectionDTO> sections = new HashMap<>();

	private final Set<String> pages = new HashSet<>();

	private final Set<String> functionInputs = new HashSet<>();

	private final Set<String> selections = new HashSet<>();

	private final Map<String, Set<String>> dependencies = new HashMap<>();

	private final Map<String, Integer> leafCounts = new HashMap<>();

	/**
	 * @param definition 已确认标识唯一的定义，前置索引允许引用后续页面或变量
	 */
	WorkshopInteractionValidator(WorkshopDefinitionDTO definition) {
		this.definition = definition;
		for (WorkshopVariableDTO variable : this.definition.variables())
			this.variables.put(variable.id(), variable);
		for (WorkshopPageDTO page : this.definition.pages()) {
			this.pages.add(page.id());
			for (WorkshopSectionDTO section : page.sections()) {
				this.sections.put(section.id(), section);
				for (WorkshopWidgetDTO widget : section.widgets()) {
					if ("FUNCTION".equals(widget.kind()))
						collectInputs(widget.bindings());
					if (!widget.selection().isEmpty())
						collectSelection(widget);
					for (String output : WorkshopSetQueries.agentOutputs(widget))
						registerSelection(output);
					if (widget.analysis() != null) {
						dependOn(widget.analysis().filterSource(), widget.source());
						if (widget.analysis().function() != null)
							collectInputs(widget.analysis().function().bindings());
						for (WorkshopLayerDTO layer : widget.analysis().layers()) {
							dependOn(layer.filterSource(), layer.source());
							if (layer.function() != null)
								collectInputs(layer.function().bindings());
						}
					}
					WorkshopControlDTO control = widget.control();
					if (control != null) {
						dependOn(control.filterSource(), control.optionsSource());
						dependOn(control.filterSource(), control.variable());
						dependOn(control.filterSource(), control.endVariable());
						dependOn(control.variable(), control.optionsSource());
						dependOn(control.variable(), control.optionsVariable());
					}
				}
			}
		}
	}

	/**
	 * @param bindings 仅收集直接引用变量的参数，保留双美元符号转义
	 */
	private void collectInputs(Map<String, String> bindings) {
		for (String expression : bindings.values()) {
			if (expression.startsWith("$var."))
				this.functionInputs.add(expression.substring(5));
			else if (expression.startsWith("$set."))
				objectSet(expression.substring(5));
		}
	}

	/**
	 * 先登记全部选择器的输出，避免跨页或后置的选择器形成间接循环。
	 * @param widget 带多选输出的组件
	 */
	private void collectSelection(WorkshopWidgetDTO widget) {
		if (!"OBJECT_SELECTOR".equals(widget.kind()))
			throw invalid("只有多选对象选择器允许写入对象集合");
		WorkshopVariableDTO output = registerSelection(widget.selection());
		if (!widget.source().isEmpty()) {
			WorkshopVariableDTO source = variable(widget.source());
			if (!"OBJECT_SET".equals(source.kind()) || !output.typeId().equals(source.typeId()))
				throw invalid("多选的输出和来源必须为同类型对象集合");
		}
		dependOn(output.id(), widget.source());
	}

	/**
	 * @param id 接收选择器或助手结果的变量
	 * @return 仅有一个写入来源的基础集合
	 */
	private WorkshopVariableDTO registerSelection(String id) {
		WorkshopVariableDTO output = variable(id);
		if (!"OBJECT_SET".equals(output.kind()) || output.transform() != null || output.typeId().isEmpty())
			throw invalid("集合输出必须为已绑定类型的基础对象集合");
		if (!this.selections.add(output.id()))
			throw invalid("同一对象集合只能接收一个选择器或助手变量的结果");
		return output;
	}

	/**
	 * 收集选择器与图表跨组件的联动依赖。允许多个组件为同一个集合叠加条件。
	 * @param target 接收筛选、选择结果的变量
	 * @param source 提供候选项、分组或筛选值的变量
	 */
	private void dependOn(String target, String source) {
		if (hasValue(target) && hasValue(source))
			this.dependencies.computeIfAbsent(target, key -> new HashSet<>()).add(source);
	}

	/**
	 * @param value 未绑定时可省略或传空串的配置
	 * @return 是否已填写
	 */
	private boolean hasValue(String value) {
		return value != null && !value.isEmpty();
	}

	/**
	 * 检查变量、布局与事件。
	 * @throws BusinessException 引用失效、类型不兼容或依赖成环
	 */
	void validate() {
		Set<String> visiting = new HashSet<>();
		for (WorkshopVariableDTO variable : this.definition.variables())
			validateTransform(variable, visiting);
		for (WorkshopPageDTO page : this.definition.pages()) {
			Map<String, WorkshopSectionDTO> local = new HashMap<>();
			for (WorkshopSectionDTO section : page.sections())
				local.put(section.id(), section);
			for (WorkshopSectionDTO section : page.sections()) {
				if (section.layout() != null)
					validateLayout(section, local);
				for (WorkshopWidgetDTO widget : section.widgets())
					validateWidget(widget);
			}
		}
		LOG.trace("应用内部引用检查完成 pages={} sections={} variables={}", this.pages.size(), this.sections.size(),
				this.variables.size());
	}

	/**
	 * 递归深度由全应用变量总数约束。已完成节点缓存展开次数，重复引用仍计入对象查询规模。
	 * @param variable 待检查的变量
	 * @param visiting 当前依赖路径，回到路径上的节点即为循环
	 * @return 基础对象集合叶子数，标量为零
	 */
	private int validateTransform(WorkshopVariableDTO variable, Set<String> visiting) {
		Integer cached = this.leafCounts.get(variable.id());
		if (cached != null)
			return cached;
		if (!visiting.add(variable.id()))
			throw invalid("变量转换存在循环引用");
		if ("STRING_ARRAY".equals(variable.kind()) && this.functionInputs.contains(variable.id()))
			throw invalid("函数参数只能绑定静态标量变量");
		int leaves = "OBJECT_SET".equals(variable.kind()) ? 1 : 0;
		// 跨组件联动不增加单次查询的表达式规模，但必须检查与集合运算混合形成的环。
		for (String source : this.dependencies.getOrDefault(variable.id(), Set.of()))
			validateTransform(variable(source), visiting);
		WorkshopTransformDTO transform = variable.transform();
		if (transform != null) {
			if (!variable.value().isEmpty())
				throw invalid("派生变量不能同时配置静态值");
			if (this.functionInputs.contains(variable.id()))
				throw invalid("函数参数只能绑定静态标量变量");
			WorkshopVariableDTO left = variable(transform.left());
			boolean unary = switch (transform.kind()) {
				case "UPPER", "LOWER", "NOT" -> true;
				default -> false;
			};
			if (unary != transform.right().isEmpty())
				throw invalid("变量转换的输入数量不正确");
			// 单输入转换仅检查左侧类型，不重复累计依赖。
			WorkshopVariableDTO right = unary ? left : variable(transform.right());
			checkTypes(variable, left, right);
			leaves = validateTransform(left, visiting);
			if (!unary)
				leaves += validateTransform(right, visiting);
			if (leaves > 16)
				throw invalid("对象集合运算展开后最多引用 16 个基础集合");
		}
		visiting.remove(variable.id());
		this.leafCounts.put(variable.id(), leaves);
		return leaves;
	}

	/**
	 * @param result 派生变量
	 * @param left 第一个输入
	 * @param right 第二个输入，单输入时等于第一个
	 */
	private void checkTypes(WorkshopVariableDTO result, WorkshopVariableDTO left, WorkshopVariableDTO right) {
		boolean matches = switch (result.transform().kind()) {
			case "UPPER", "LOWER", "CONCAT" -> "STRING".equals(left.kind()) && "STRING".equals(result.kind());
			case "ADD" -> "NUMBER".equals(left.kind()) && "NUMBER".equals(result.kind());
			case "NOT", "AND", "OR" -> "BOOLEAN".equals(left.kind()) && "BOOLEAN".equals(result.kind());
			case "EQUALS" ->
				!Set.of("OBJECT_SET", "STRING_ARRAY").contains(left.kind()) && "BOOLEAN".equals(result.kind());
			case "INTERSECT", "UNION", "SUBTRACT" ->
				"OBJECT_SET".equals(left.kind()) && "OBJECT_SET".equals(result.kind()) && !result.typeId().isBlank()
						&& result.typeId().equals(left.typeId()) && result.typeId().equals(right.typeId());
			default -> false;
		};
		if (!matches || !left.kind().equals(right.kind()))
			throw invalid("变量转换的输入和结果类型不匹配");
	}

	/**
	 * @param section 当前分区
	 * @param local 仅在本页解析父分区，浮层可包含普通分区
	 */
	private void validateLayout(WorkshopSectionDTO section, Map<String, WorkshopSectionDTO> local) {
		WorkshopLayoutDTO layout = section.layout();
		checkSize(layout.width());
		checkSize(layout.height());
		boolean overlay = !"INLINE".equals(layout.mode());
		if (overlay && (!layout.parent().isEmpty() || layout.collapsible()))
			throw invalid("浮层必须位于页面根级且不能折叠");
		if (layout.collapsed() && !layout.collapsible())
			throw invalid("请先启用分区折叠");
		checkCondition(layout.visibleWhen());
		if (!layout.stateVariable().isEmpty()) {
			if (!overlay && !layout.collapsible())
				throw invalid("普通分区需要启用折叠才能绑定状态变量");
			checkCondition(layout.stateVariable());
			writable(layout.stateVariable());
		}
		int depth = 1;
		while (layout != null && !layout.parent().isEmpty()) {
			WorkshopSectionDTO parent = local.get(layout.parent());
			if (parent == null)
				throw invalid("父分区必须在同一页面");
			// 同时拒绝自引用和任意环，无须递归构建不可信分区树。
			if (++depth > 4)
				throw invalid("分区不能循环嵌套且最多支持四层");
			layout = parent.layout();
		}
	}

	/**
	 * @param size 像素尺寸，零为自动
	 */
	private void checkSize(int size) {
		if (size != 0 && (size < 120 || size > 1600))
			throw invalid("分区尺寸应为自动或 120 至 1600 像素");
	}

	/**
	 * 允许草稿缺少配置，已经填写的内部引用和配置种类必须有效。
	 * @param widget 当前组件
	 */
	private void validateWidget(WorkshopWidgetDTO widget) {
		String kind = widget.kind();
		if (!widget.resultVariable().isEmpty())
			writable(widget.resultVariable());
		String controlType = controlType(kind);
		if ((!controlType.isEmpty() || "BUTTON_GROUP".equals(kind))
				&& (!widget.source().isEmpty() || !widget.fields().isEmpty()))
			throw invalid("输入控件和按钮组不能绑定对象属性");
		if (!widget.source().isEmpty() && !"OBJECT_SET".equals(variable(widget.source()).kind()))
			throw invalid("组件来源必须为对象集合");
		if (widget.control() != null)
			validateControl(widget.control(), kind, controlType);
		if (widget.analysis() != null)
			validateAnalysis(widget);
		if ((Set.of("PIVOT", "XY").contains(kind) && widget.fields().size() > 2)
				|| ("PIE".equals(kind) && widget.fields().size() > 1))
			throw invalid("透视表和 XY 图最多支持两个维度，饼图最多支持一个维度");
		if (!widget.buttons().isEmpty()) {
			if (!"BUTTON_GROUP".equals(kind) || widget.buttons().size() > 12)
				throw invalid("按钮配置仅适用于按钮组，每组最多 12 个");
			for (WorkshopButtonDTO button : widget.buttons()) {
				checkCondition(button.disabledWhen());
				validateEvents(button.events());
			}
		}
		if (!widget.events().isEmpty()) {
			if (controlType.isEmpty() && !Set
				.of("BUTTON", "TABLE", "ACTION", "LIST", "OBJECT_PICKER", "OBJECT_SELECTOR", "XY", "PIE", "FUNCTION",
						"AGENT")
				.contains(kind))
				throw invalid("组件不支持事件配置");
			validateEvents(widget.events());
		}
	}

	/**
	 * @param kind 组件种类
	 * @return 允许控件写入的类型，无绑定时为空
	 */
	static String controlType(String kind) {
		return switch (kind) {
			case "DROPDOWN", "DATE_PICKER", "TEXT_INPUT" -> "STRING";
			case "CHECKBOX" -> "BOOLEAN";
			case "NUMBER_INPUT" -> "NUMBER";
			default -> "";
		};
	}

	/**
	 * @param control 输入配置
	 * @param kind 控件种类
	 * @param type 目标变量的预期类型
	 */
	private void validateControl(WorkshopControlDTO control, String kind, String type) {
		if (type.isEmpty() || control.multiline() && !"TEXT_INPUT".equals(kind))
			throw invalid("输入配置与组件类型不匹配");
		boolean date = "DATE_PICKER".equals(kind);
		boolean dropdown = "DROPDOWN".equals(kind);
		String output = Boolean.TRUE.equals(control.multiple()) ? "STRING_ARRAY" : type;
		if (!control.variable().isEmpty() && !output.equals(writable(control.variable()).kind()))
			throw invalid("输入控件与目标变量类型不匹配");
		if (!date && (control.range() != null || hasValue(control.endVariable()) || control.dateTime() != null))
			throw invalid("仅日期控件可以设置区间和时间");
		if (control.dateTime() != null) {
			String zone = control.dateTime().zone();
			if (!zone.isEmpty() && !ZoneId.getAvailableZoneIds().contains(zone))
				throw invalid("请选择有效的 IANA 时区或使用浏览器本地时区");
		}
		if (hasValue(control.endVariable())
				&& (!Boolean.TRUE.equals(control.range()) || control.endVariable().equals(control.variable())
						|| !"STRING".equals(writable(control.endVariable()).kind())))
			throw invalid("日期范围需使用两个不同的可写字符串变量");
		if (hasValue(control.filterSource()) || hasValue(control.filterProperty())) {
			if ((!date && !dropdown) || !hasValue(control.filterSource()))
				throw invalid("日期和字符串选择器需要指定筛选目标集合");
			objectSet(control.filterSource());
		}
		if (dropdown)
			validateSelector(control);
		else if (!control.options().isEmpty() || control.multiple() != null || control.presentation() != null
				|| hasValue(control.optionsVariable()) || hasValue(control.optionsSource())
				|| hasValue(control.optionsProperty()))
			throw invalid("仅字符串选择器可以配置选项和多选");
	}

	/**
	 * @param control 选项来源可为固定选项、数组或对象属性，不允许在同一个控件混用
	 */
	private void validateSelector(WorkshopControlDTO control) {
		boolean array = hasValue(control.optionsVariable());
		boolean objects = hasValue(control.optionsSource());
		if ((array && objects) || ((array || objects) && !control.options().isEmpty()))
			throw invalid("字符串选择器只能配置一种选项来源");
		if (array && (!"STRING_ARRAY".equals(variable(control.optionsVariable()).kind())
				|| control.optionsVariable().equals(control.variable())))
			throw invalid("动态选项需使用独立的字符串数组");
		if (objects)
			objectSet(control.optionsSource());
		else if (hasValue(control.optionsProperty()))
			throw invalid("生成选项的属性必须绑定对象集合");
		WorkshopDefinitionValidator.validateOptions(control.options(), 128);
	}

	/**
	 * @param id 已填写的集合标识
	 * @return 已绑定类型的集合变量
	 */
	private WorkshopVariableDTO objectSet(String id) {
		WorkshopVariableDTO set = variable(id);
		if (!"OBJECT_SET".equals(set.kind()) || set.typeId().isEmpty())
			throw invalid("请选择已绑定类型的对象集合");
		return set;
	}

	/**
	 * @param widget 图表或透视表的维度、度量与联动设置
	 */
	private void validateAnalysis(WorkshopWidgetDTO widget) {
		WorkshopAnalysisDTO analysis = widget.analysis();
		String kind = widget.kind();
		boolean valid = switch (kind) {
			case "PIVOT" -> "TABLE".equals(analysis.display());
			case "XY" -> Set.of("BAR", "LINE", "AREA", "SCATTER").contains(analysis.display());
			case "PIE" -> Set.of("PIE", "DONUT").contains(analysis.display());
			default -> false;
		};
		if (!valid)
			throw invalid("图表展示形式与组件类型不匹配");
		if ("PIVOT".equals(kind) && hasValue(analysis.filterSource()))
			throw invalid("透视表不支持图表选择筛选");
		validateChartFilter(widget.source(), analysis.filterSource());
		if (!"XY".equals(kind) && (analysis.axis() != null || analysis.layerName() != null
				|| analysis.leftTitle() != null || analysis.rightTitle() != null || !analysis.layers().isEmpty()
				|| analysis.leftScale() != null || analysis.rightScale() != null || analysis.function() != null))
			throw invalid("仅 XY 图可以设置数值轴和图层");
		if (analysis.function() != null && (!widget.fields().isEmpty() || !analysis.series().isEmpty()
				|| !"COUNT".equals(analysis.operator()) || hasValue(analysis.filterSource())))
			throw invalid("函数图层不能同时配置对象聚合或筛选目标");
		if (analysis.layers().size() > 3)
			throw invalid("XY 图最多支持三个附加图层");
		for (WorkshopLayerDTO layer : analysis.layers()) {
			validateChartFilter(layer.source(), layer.filterSource());
			if (layer.function() != null && (!layer.fields().isEmpty() || !"COUNT".equals(layer.operator())
					|| hasValue(layer.filterSource())))
				throw invalid("函数图层不能同时配置对象聚合或筛选目标");
			if (layer.fields().size() > 2 || new HashSet<>(layer.fields()).size() != layer.fields().size())
				throw invalid("每个图层最多支持两个不同的分组属性");
			if ("COUNT".equals(layer.operator()) && !layer.measure().isEmpty())
				throw invalid("图层计数不能指定数值属性");
		}
		if (!analysis.series().isEmpty()
				&& (!"XY".equals(kind) || widget.fields().size() > 1 || analysis.series().size() > 3))
			throw invalid("单维 XY 图最多支持三个附加度量");
		// 草稿中的空数值属性尚未配置，发布时再要求每个度量完整。
		Set<WorkshopSeriesDTO> metrics = new HashSet<>();
		var configured = new ArrayList<>(analysis.series());
		configured.add(new WorkshopSeriesDTO(analysis.operator(), analysis.measure()));
		for (WorkshopSeriesDTO metric : configured) {
			// 左右轴只改变展示比例，同一度量不能换轴后重复添加。
			if (("COUNT".equals(metric.operator()) || !metric.measure().isEmpty())
					&& !metrics.add(new WorkshopSeriesDTO(metric.operator(), metric.measure())))
				throw invalid("聚合度量不能重复");
			if ("COUNT".equals(metric.operator()) && !metric.measure().isEmpty())
				throw invalid("计数不能指定数值属性");
		}
	}

	/**
	 * 图层可以使用不同对象类型，但选中分组只能筛选与该层同类型的集合。
	 * @param source 当前图层的输入集合
	 * @param target 接收筛选条件的目标集合
	 */
	private void validateChartFilter(String source, String target) {
		if (hasValue(source) && !"OBJECT_SET".equals(variable(source).kind()))
			throw invalid("图层来源必须为对象集合");
		if (!hasValue(target))
			return;
		WorkshopVariableDTO output = objectSet(target);
		if (hasValue(source) && !output.typeId().equals(objectSet(source).typeId()))
			throw invalid("图表筛选的目标和来源必须为同类型对象集合");
	}

	/**
	 * @param events 组件或组内单个按钮的事件
	 */
	private void validateEvents(List<WorkshopEventDTO> events) {
		if (events.size() > 20)
			throw invalid("每个触发入口最多支持 20 个事件");
		for (WorkshopEventDTO event : events) {
			checkCondition(event.when());
			if (!"SET".equals(event.kind()) && !event.source().isEmpty())
				throw invalid("只有赋值事件可指定来源变量");
			String target = event.target();
			switch (event.kind()) {
				case "SET" -> {
					WorkshopVariableDTO destination = writable(target);
					if ("OBJECT_SET".equals(destination.kind())
							|| !destination.kind().equals(variable(event.source()).kind()))
						throw invalid("赋值的来源和目标必须为同类型标量或字符串数组");
				}
				case "RESET" -> {
					// 对象集合仅重置查询状态，不改写派生定义。
					if (!"OBJECT_SET".equals(variable(target).kind()))
						writable(target);
				}
				case "RECOMPUTE" -> {
					WorkshopVariableDTO input = variable(target);
					if (input.transform() == null && !"OBJECT_SET".equals(input.kind()))
						throw invalid("只能重新计算派生变量或对象集合");
				}
				case "NAVIGATE" -> {
					if (!this.pages.contains(target))
						throw invalid("事件引用的页面不存在");
				}
				case "OPEN", "CLOSE", "TOGGLE", "EXPAND", "COLLAPSE" -> checkSectionEvent(event);
				default -> throw invalid("事件类型不支持");
			}
		}
	}

	/**
	 * @param event 目标为可折叠分区或浮层的事件，可跨页面引用
	 */
	private void checkSectionEvent(WorkshopEventDTO event) {
		WorkshopSectionDTO target = this.sections.get(event.target());
		if (target == null || target.layout() == null)
			throw invalid("事件未指向有效的浮层或可折叠分区");
		WorkshopLayoutDTO layout = target.layout();
		boolean overlay = !"INLINE".equals(layout.mode());
		boolean valid = switch (event.kind()) {
			case "OPEN", "CLOSE" -> overlay;
			case "EXPAND", "COLLAPSE" -> layout.collapsible();
			default -> overlay || layout.collapsible();
		};
		if (!valid)
			throw invalid("事件与目标分区的展示方式不匹配");
	}

	/**
	 * @param id 条件变量标识，空表示无条件
	 */
	private void checkCondition(String id) {
		if (!id.isEmpty() && !"BOOLEAN".equals(variable(id).kind()))
			throw invalid("条件必须使用布尔变量");
	}

	/**
	 * @param id 写入目标标识
	 * @return 允许改变状态的基础变量
	 */
	private WorkshopVariableDTO writable(String id) {
		WorkshopVariableDTO target = variable(id);
		if (target.transform() != null || this.functionInputs.contains(id))
			throw invalid("派生变量和函数输入变量不能作为写入目标");
		return target;
	}

	/**
	 * @param id 变量标识
	 * @return 当前定义中的变量
	 */
	private WorkshopVariableDTO variable(String id) {
		WorkshopVariableDTO result = this.variables.get(id);
		if (result == null)
			throw invalid("引用的变量不存在");
		return result;
	}

	/**
	 * @param message 不含用户输入的失败原因
	 * @return 应用结构错误
	 */
	private BusinessException invalid(String message) {
		LOG.debug("应用内部引用校验未通过 reason={}", message);
		return new BusinessException(422, "WORKSHOP_INVALID", message);
	}

}
