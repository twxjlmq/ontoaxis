package io.ontoaxis.workshop.service.impl;

import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeParseException;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.core.util.SafeLogger;
import io.ontoaxis.logic.service.FunctionRegistry;
import io.ontoaxis.object.service.ActionExecutionService;
import io.ontoaxis.object.dto.ObjectQueryDTO;
import io.ontoaxis.object.service.ObjectEventFeed;
import io.ontoaxis.object.service.SavedObjectSetReader;
import io.ontoaxis.workshop.dto.WorkshopAnalysisDTO;
import io.ontoaxis.workshop.dto.WorkshopControlDTO;
import io.ontoaxis.workshop.dto.WorkshopDefinitionDTO;
import io.ontoaxis.workshop.dto.WorkshopLayerDTO;
import io.ontoaxis.workshop.dto.WorkshopLayerFunctionDTO;
import io.ontoaxis.workshop.dto.WorkshopSeriesDTO;
import io.ontoaxis.workshop.dto.WorkshopVariableDTO;
import io.ontoaxis.workshop.dto.WorkshopWidgetDTO;
import io.ontoaxis.workshop.security.WorkshopAccess;
import io.ontoaxis.workshop.service.AgentReader;
import org.springframework.stereotype.Service;

/**
 * 按当前发布人可用的对象属性、函数签名和动作定义校验页面。控件不拥有额外数据访问权。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Service
public class WorkshopBindingService {

	private static final SafeLogger LOG = SafeLogger.getLogger(WorkshopBindingService.class);

	private static final Pattern TIMESTAMP = Pattern
		.compile("[0-9]{4}-[0-9]{2}-[0-9]{2}T[0-9]{2}:[0-9]{2}(:[0-9]{2}([.][0-9]{1,3})?)?(Z|[+-][0-9]{2}:[0-9]{2})");

	private final ObjectEventFeed objectEventFeed;

	private final WorkshopAccess workshopAccess;

	private final FunctionRegistry functionRegistry;

	private final ActionExecutionService actionExecutionService;

	private final SavedObjectSetReader savedObjectSetReader;

	private final AgentReader agentReader;

	/** 复用本体的发布属性、动作入口和 Logic 参数校验。 */
	public WorkshopBindingService(ObjectEventFeed objectEventFeed, WorkshopAccess workshopAccess,
			FunctionRegistry functionRegistry, ActionExecutionService actionExecutionService,
			SavedObjectSetReader savedObjectSetReader, AgentReader agentReader) {
		this.agentReader = agentReader;
		this.objectEventFeed = objectEventFeed;
		this.workshopAccess = workshopAccess;
		this.functionRegistry = functionRegistry;
		this.actionExecutionService = actionExecutionService;
		this.savedObjectSetReader = savedObjectSetReader;
	}

	/** 只读校验新发布或回退的完整快照，引用失效时保留原线上版本。 */
	public void validate(AuthenticatedIdentity actor, WorkshopDefinitionDTO definition) {
		Map<String, Map<String, String>> properties = new HashMap<>();
		var widgets = definition.pages()
			.stream()
			.flatMap(page -> page.sections().stream())
			.flatMap(section -> section.widgets().stream())
			.toList();
		if (widgets.isEmpty())
			throw invalid("页面中至少需要一个组件");
		if (definition.variables().stream().anyMatch(v -> "OBJECT_SET".equals(v.kind()))) {
			this.workshopAccess.requireObjects(actor, widgets.stream().anyMatch(w -> "GRAPH".equals(w.kind())));
		}
		for (var variable : definition.variables()) {
			if ("OBJECT_SET".equals(variable.kind())) {
				var fields = properties.computeIfAbsent(variable.typeId(), id -> visible(actor, id));
				if (fields.isEmpty())
					throw invalid("请选择可用的已发布对象类型");
			}
		}
		var savedIds = definition.variables()
			.stream()
			.map(WorkshopVariableDTO::savedSetId)
			.filter(id -> !id.isEmpty())
			.distinct()
			.sorted()
			.toList();
		if (!savedIds.isEmpty()) {
			this.workshopAccess.requireSavedSets(actor);
			savedIds.forEach(id -> this.savedObjectSetReader.reserve(actor, id));
		}
		WorkshopSetQueries.validateSizes(definition, variable -> savedQuery(actor, variable));
		Map<String, Map<String, String>> agentInputs = new HashMap<>();
		for (var widget : widgets) {
			try {
				if ("AGENT".equals(widget.kind()))
					validateAgent(actor, definition, widget, agentInputs);
				else
					validateWidget(actor, definition, widget, properties);
			}
			catch (BusinessException failure) {
				LOG.warn("Workshop 组件绑定无效 widget={} kind={} code={}", widget.id(), widget.kind(), failure.code(),
						failure);
				throw failure;
			}
		}
		LOG.debug("Workshop 发布依赖核验完成 widgets={} sources={}", widgets.size(), properties.size());
	}

	/**
	 * @param actor 本轮调用人
	 * @param variable 声明固定集合的基础变量
	 * @return 当前可见的查询条件及固定成员
	 */
	ObjectQueryDTO savedQuery(AuthenticatedIdentity actor, WorkshopVariableDTO variable) {
		this.workshopAccess.requireSavedSets(actor);
		var saved = this.savedObjectSetReader.detail(actor, variable.savedSetId(), variable.savedSetVersion());
		if (!saved.summary().typeId().equalsIgnoreCase(variable.typeId()))
			throw invalid("已保存的集合与变量对象类型不匹配");
		return saved.query();
	}

	/**
	 * @param definition 当前应用快照
	 * @param widget 函数组件
	 * @param type 实际返回类型
	 */
	void validateOutput(WorkshopDefinitionDTO definition, WorkshopWidgetDTO widget, String type) {
		String target = widget.resultVariable();
		if (target.isEmpty())
			return;
		boolean writable = Set.of("STRING", "NUMBER", "BOOLEAN").contains(type) && definition.variables()
			.stream()
			.anyMatch(v -> v.id().equals(target) && v.kind().equals(type) && v.transform() == null);
		if (!writable || widget.bindings().containsValue("$var." + target))
			throw invalid("组件结果需要写入同类型、未作为当前输入的可写标量变量");
	}

	/**
	 * 输入为可见文本，输出为明确配置回写的集合。应用不能替换助手固定的集合范围。
	 * @param actor 当前发布人
	 * @param definition 发布快照
	 * @param widget 助手组件
	 * @param inputs 本次发布中相同版本共用的可绑定变量
	 */
	private void validateAgent(AuthenticatedIdentity actor, WorkshopDefinitionDTO definition, WorkshopWidgetDTO widget,
			Map<String, Map<String, String>> inputs) {
		if (widget.refId().isBlank() || widget.version() < 1 || !widget.source().isEmpty() || !widget.fields().isEmpty()
				|| !widget.selection().isEmpty())
			throw invalid("请选择已发布助手并使用变量绑定");
		this.workshopAccess.requireAgent(actor);
		var names = inputs.computeIfAbsent(widget.refId() + ":" + widget.version(),
				key -> this.agentReader.inputs(actor, widget.refId(), widget.version()));
		for (var binding : widget.bindings().entrySet()) {
			String type = names.get(binding.getKey());
			if (type == null)
				throw invalid("所选助手版本没有开放该绑定变量");
			String expression = binding.getValue();
			if (type.isEmpty()) {
				if (definition.variables()
					.stream()
					.noneMatch(v -> "STRING".equals(v.kind()) && expression.equals("$var." + v.id())))
					throw invalid("助手输入只能使用应用的字符串变量");
			}
			else if (definition.variables()
				.stream()
				.noneMatch(v -> "OBJECT_SET".equals(v.kind()) && v.transform() == null
						&& type.equalsIgnoreCase(v.typeId()) && expression.equals("$output." + v.id())))
				throw invalid("助手的对象集合输出只能绑定同类型的基础集合变量");
		}
		validateOutput(definition, widget, "STRING");
	}

	/** 仅校验当前选中的组件，不用其他页面的配置替代当前绑定。 */
	private void validateWidget(AuthenticatedIdentity actor, WorkshopDefinitionDTO definition, WorkshopWidgetDTO widget,
			Map<String, Map<String, String>> properties) {
		boolean function = "FUNCTION".equals(widget.kind());
		boolean action = "ACTION".equals(widget.kind());
		if (!function && !widget.bindings().isEmpty())
			throw invalid("只有函数组件可以映射函数参数");
		if ((function || action) ? widget.refId().isEmpty() || widget.version() < 1
				: !widget.refId().isEmpty() || widget.version() != 0)
			throw invalid("请检查组件的资源和发布版本");
		if (!WorkshopInteractionValidator.controlType(widget.kind()).isEmpty()) {
			validateControl(definition, widget, properties);
			return;
		}
		if ("BUTTON_GROUP".equals(widget.kind())) {
			if (widget.buttons().isEmpty() || widget.buttons().stream().anyMatch(b -> b.events().isEmpty()))
				throw invalid("按钮组不能为空，且每个按钮至少需要一个事件");
			return;
		}
		if ("TEXT".equals(widget.kind()) || "BUTTON".equals(widget.kind())) {
			if (!widget.source().isEmpty() || !widget.fields().isEmpty())
				throw invalid("文本和按钮组件不能绑定对象属性");
			if ("BUTTON".equals(widget.kind()) && widget.events().isEmpty())
				throw invalid("请为按钮配置至少一个事件");
			return;
		}
		String typeId = optionalSource(definition, widget.source());
		boolean functionLayer = widget.analysis() != null && widget.analysis().function() != null;
		if (typeId.isEmpty() && !function && !functionLayer)
			throw invalid("请先为组件选择对象集合");
		Map<String, String> types = properties.getOrDefault(typeId, Map.of());
		Set<String> fields = types.keySet();
		if (!fields.containsAll(widget.fields()))
			throw invalid("组件引用的对象属性不可用");
		if ("CHART".equals(widget.kind()) && widget.fields().size() != 1)
			throw invalid("柱状图需要选择一个分组属性");
		if ("OBJECT_SELECTOR".equals(widget.kind()) && widget.selection().isEmpty())
			throw invalid("请为多选对象选择器指定输出集合");
		if (Set.of("PIVOT", "XY", "PIE").contains(widget.kind()))
			validateAnalysis(actor, definition, widget, types, properties);
		if (action) {
			var target = this.actionExecutionService.requireDefinition(actor, widget.refId(), widget.version());
			if (!target.typeId().equalsIgnoreCase(typeId))
				throw invalid("动作所属对象类型与组件的对象集合不一致");
		}
		if (function) {
			String type = validateFunction(actor, definition, WorkshopLayerFunctionDTO.fromWidget(widget), fields,
					false);
			validateOutput(definition, widget, type);
		}
	}

	/**
	 * 复用发布时按对象类型取得的可见属性，动态选项和接收筛选的集合均无额外访问权。
	 * @param definition 已通过内部依赖校验的应用定义
	 * @param widget 需要绑定的输入控件
	 * @param properties 按类型缓存的可见属性及其类型
	 */
	private void validateControl(WorkshopDefinitionDTO definition, WorkshopWidgetDTO widget,
			Map<String, Map<String, String>> properties) {
		WorkshopControlDTO control = widget.control();
		if (control == null || control.variable().isEmpty())
			throw invalid("请为输入控件绑定可写变量");
		boolean date = "DATE_PICKER".equals(widget.kind());
		boolean timestamp = control.dateTime() != null;
		boolean filtered = control.filterSource() != null && !control.filterSource().isEmpty();
		if (Boolean.TRUE.equals(control.range())) {
			if (control.endVariable() == null || control.endVariable().isEmpty())
				throw invalid("请选择结束日期变量");
			Instant start = initialDate(definition, control.variable(), timestamp);
			Instant end = initialDate(definition, control.endVariable(), timestamp);
			if ((start == null) != (end == null))
				throw invalid("日期范围的初始值需同时设置或同时留空");
			if (start != null && end.isBefore(start))
				throw invalid("日期范围的结束日期不能早于开始日期");
		}
		else if (date && (timestamp || filtered)) {
			initialDate(definition, control.variable(), timestamp);
		}
		if (control.optionsSource() != null && !control.optionsSource().isEmpty())
			validateProperty(definition, properties, control.optionsSource(), control.optionsProperty(), "STRING");
		else if ("DROPDOWN".equals(widget.kind()) && control.options().isEmpty()
				&& (control.optionsVariable() == null || control.optionsVariable().isEmpty()))
			throw invalid("请配置固定或动态字符串选项");
		if (filtered) {
			String expected = timestamp ? "DATETIME" : date ? "DATE" : "STRING";
			validateProperty(definition, properties, control.filterSource(), control.filterProperty(), expected);
		}
	}

	/**
	 * @param definition 应用定义
	 * @param id 日期控件绑定的字符串变量标识
	 * @param timestamp 为真时只接受带明确偏移的时间点，日期使用同一零时刻比较先后
	 * @return 已消除时区差异的比较值，未设置时返回空
	 */
	private Instant initialDate(WorkshopDefinitionDTO definition, String id, boolean timestamp) {
		String value = scalar(definition, id);
		if (value.isEmpty())
			return null;
		try {
			if (timestamp) {
				if (!TIMESTAMP.matcher(value).matches())
					throw invalid("日期时间初始值应包含时区偏移且精度最多为毫秒");
				return OffsetDateTime.parse(value).toInstant();
			}
			if (value.length() != 10)
				throw invalid("日期初始值应使用 YYYY-MM-DD 格式");
			return LocalDate.parse(value).atStartOfDay().toInstant(ZoneOffset.UTC);
		}
		catch (DateTimeParseException failure) {
			throw invalid(timestamp ? "请使用有效的日期时间和时区偏移" : "日期初始值应为有效的日历日期");
		}
	}

	/**
	 * @param definition 应用定义
	 * @param properties 当前主体可用的对象属性
	 * @param variable 来源或筛选目标集合
	 * @param property 选项来源或联动属性
	 * @param expected 控件要求的属性类型
	 */
	private void validateProperty(WorkshopDefinitionDTO definition, Map<String, Map<String, String>> properties,
			String variable, String property, String expected) {
		Map<String, String> fields = properties.get(source(definition, variable));
		if (property == null || !expected.equals(fields.get(property)))
			throw invalid("控件引用的属性不可用或类型不匹配");
	}

	/**
	 * @param actor 发布人
	 * @param definition 已完成依赖校验的应用
	 * @param widget 需要完整维度和聚合定义的组件
	 * @param types 主图层已发布且对当前主体可见的属性类型
	 * @param properties 每个对象类型独立的可见属性索引
	 */
	private void validateAnalysis(AuthenticatedIdentity actor, WorkshopDefinitionDTO definition,
			WorkshopWidgetDTO widget, Map<String, String> types, Map<String, Map<String, String>> properties) {

		WorkshopAnalysisDTO analysis = widget.analysis();
		if (analysis == null || (analysis.function() == null && widget.fields().isEmpty()))
			throw invalid("请检查分组维度和聚合设置");
		// 函数按返回的键对齐；多个对象层仍须使用同一横轴属性类型。
		String horizontalType = null;
		if (analysis.function() != null) {
			validateFunction(actor, definition, analysis.function(), types.keySet(), true);
		}
		else {
			validateMeasure(analysis.operator(), analysis.measure(), types);
			for (WorkshopSeriesDTO series : analysis.series())
				validateMeasure(series.operator(), series.measure(), types);
			horizontalType = types.get(widget.fields().getFirst());
		}
		for (WorkshopLayerDTO layer : analysis.layers()) {
			String typeId = optionalSource(definition, layer.source());
			Map<String, String> layerTypes = properties.getOrDefault(typeId, Map.of());
			if (layer.function() != null) {
				validateFunction(actor, definition, layer.function(), layerTypes.keySet(), true);
				continue;
			}
			if (layer.fields().isEmpty() || !layerTypes.keySet().containsAll(layer.fields()))
				throw invalid("请为每个图层选择可见的分组属性");
			if (horizontalType == null)
				horizontalType = layerTypes.get(layer.fields().getFirst());
			else if (!horizontalType.equals(layerTypes.get(layer.fields().getFirst())))
				throw invalid("各图层的横轴属性类型必须一致");
			validateMeasure(layer.operator(), layer.measure(), layerTypes);
		}
	}

	/**
	 * @param operator 聚合方式
	 * @param measure 数值属性名
	 * @param types 可见属性类型
	 */
	private void validateMeasure(String operator, String measure, Map<String, String> types) {
		if (!"COUNT".equals(operator) && !Set.of("INTEGER", "DECIMAL").contains(types.getOrDefault(measure, "")))
			throw invalid("请选择可用的数值属性作为度量");
	}

	/**
	 * @param definition 应用定义
	 * @param id 可选来源集合的变量标识
	 * @return 从已有变量解析对象类型，未绑定时返回空串
	 */
	String optionalSource(WorkshopDefinitionDTO definition, String id) {
		return id.isEmpty() ? "" : source(definition, id);
	}

	/**
	 * @param definition 应用定义
	 * @param id 引用的对象集合标识
	 * @return 已绑定的对象类型
	 */
	private String source(WorkshopDefinitionDTO definition, String id) {
		return definition.variables()
			.stream()
			.filter(v -> v.id().equals(id) && "OBJECT_SET".equals(v.kind()))
			.map(WorkshopVariableDTO::typeId)
			.filter(type -> !type.isEmpty())
			.findFirst()
			.orElseThrow(() -> invalid("组件引用的对象集合不存在或尚未配置"));
	}

	/**
	 * @return 当前发布及工作定义共同允许展示的属性
	 */
	private Map<String, String> visible(AuthenticatedIdentity actor, String typeId) {
		if (typeId.isBlank())
			throw invalid("请选择对象集合的类型");
		return this.objectEventFeed.propertyTypes(actor, typeId);
	}

	/**
	 * @param actor 执行人
	 * @param definition 运行时应用定义
	 * @param function 已保存的函数绑定
	 * @param typeId 可选的对象类型
	 * @param chart 是否为图层调用
	 * @return 核验当前执行权限、对象可见性后的输出类型
	 */
	String checkFunction(AuthenticatedIdentity actor, WorkshopDefinitionDTO definition,
			WorkshopLayerFunctionDTO function, String typeId, boolean chart) {

		if (!typeId.isEmpty() || function.bindings().values().stream().anyMatch(v -> v.startsWith("$set.")))
			this.workshopAccess.requireObjects(actor, false);
		return validateFunction(actor, definition, function,
				typeId.isEmpty() ? Set.of() : visible(actor, typeId).keySet(), chart);
	}

	/**
	 * @param actor 发布或执行人
	 * @param definition 应用定义
	 * @param function 固定的函数版本与参数绑定
	 * @param fields 当前可见的对象属性
	 * @param chart 图层调用仅允许二维或三维聚合
	 * @return 固定函数签名的输出类型。动态属性在实际计算时再做类型检查。
	 */
	private String validateFunction(AuthenticatedIdentity actor, WorkshopDefinitionDTO definition,
			WorkshopLayerFunctionDTO function, Set<String> fields, boolean chart) {

		if (function.refId().isEmpty() || function.version() < 1)
			throw invalid("请选择已发布的函数版本");
		Map<String, String> constants = new HashMap<>();
		Map<String, String> setTypes = new HashMap<>();
		function.bindings().forEach((key, expression) -> {
			if (expression.startsWith("$set.")) {
				setTypes.put(key, source(definition, expression.substring(5)));
			}
			else if (expression.startsWith("$field.")) {
				if (!fields.contains(expression.substring(7)))
					throw invalid("函数引用的对象属性不可用");
			}
			else
				constants.put(key, literal(definition, expression));
		});
		String type = this.functionRegistry.validateInputs(actor, function.refId(), function.version(),
				function.bindings().keySet(), constants, setTypes);
		if (chart && !"AGGREGATION_2D".equals(type) && !"AGGREGATION_3D".equals(type))
			throw invalid("图层函数必须返回二维或三维聚合结果");
		return type;
	}

	/**
	 * @return 仅支持字面值、标量变量及转义，不递归解释输入
	 */
	String literal(WorkshopDefinitionDTO definition, String expression) {
		if (expression.startsWith("$$"))
			return expression.substring(1);
		if (expression.startsWith("$var."))
			return scalar(definition, expression.substring(5));
		if (expression.startsWith("$"))
			throw invalid("请检查参数来源，开头的美元符号需要以两个美元符号转义");
		return expression;
	}

	/**
	 * @param definition 应用定义
	 * @param id 控件或函数参数引用的静态变量
	 * @return 标量初始值
	 */
	private String scalar(WorkshopDefinitionDTO definition, String id) {
		return definition.variables()
			.stream()
			.filter(v -> v.id().equals(id) && v.transform() == null
					&& !Set.of("OBJECT_SET", "STRING_ARRAY").contains(v.kind()))
			.map(WorkshopVariableDTO::value)
			.findFirst()
			.orElseThrow(() -> invalid("引用的静态标量变量不存在"));
	}

	/**
	 * @return 不包含属性内容及计算值的绑定错误
	 */
	private BusinessException invalid(String message) {
		return new BusinessException(422, "WORKSHOP_BINDING_INVALID", message);
	}

}
