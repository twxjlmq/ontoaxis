package io.ontoaxis.workshop.service.impl;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;

import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.core.util.SafeLogger;
import io.ontoaxis.logic.service.FunctionRegistry;
import io.ontoaxis.object.service.ActionExecutionService;
import io.ontoaxis.object.service.ObjectEventFeed;
import io.ontoaxis.workshop.dto.WorkshopAnalysisDTO;
import io.ontoaxis.workshop.dto.WorkshopDefinitionDTO;
import io.ontoaxis.workshop.dto.WorkshopVariableDTO;
import io.ontoaxis.workshop.dto.WorkshopWidgetDTO;
import io.ontoaxis.workshop.security.WorkshopAccess;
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

	private final ObjectEventFeed objectEventFeed;

	private final WorkshopAccess workshopAccess;

	private final FunctionRegistry functionRegistry;

	private final ActionExecutionService actionExecutionService;

	/** 复用本体的发布属性、动作入口和 Logic 参数校验。 */
	public WorkshopBindingService(ObjectEventFeed objectEventFeed, WorkshopAccess workshopAccess,
			FunctionRegistry functionRegistry, ActionExecutionService actionExecutionService) {
		this.objectEventFeed = objectEventFeed;
		this.workshopAccess = workshopAccess;
		this.functionRegistry = functionRegistry;
		this.actionExecutionService = actionExecutionService;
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
		for (var widget : widgets) {
			try {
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
			if (widget.control() == null || widget.control().variable().isEmpty())
				throw invalid("请为输入控件绑定可写变量");
			if ("DROPDOWN".equals(widget.kind()) && widget.control().options().isEmpty())
				throw invalid("请至少添加一个下拉选项");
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
		String typeId = source(definition, widget);
		if (typeId.isEmpty() && !function)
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
			validateAnalysis(widget, types);
		if (action) {
			var target = this.actionExecutionService.requireDefinition(actor, widget.refId(), widget.version());
			if (!target.typeId().equalsIgnoreCase(typeId))
				throw invalid("动作所属对象类型与组件的对象集合不一致");
		}
		if (function)
			validateFunction(actor, definition, widget, fields);
	}

	/**
	 * @param widget 需要完整维度和聚合定义的组件
	 * @param types 已发布且对当前主体可见的属性类型
	 */
	private void validateAnalysis(WorkshopWidgetDTO widget, Map<String, String> types) {
		WorkshopAnalysisDTO analysis = widget.analysis();
		if (analysis == null || widget.fields().isEmpty())
			throw invalid("请检查分组维度和聚合设置");
		if (!"COUNT".equals(analysis.operator())
				&& !Set.of("INTEGER", "DECIMAL").contains(types.getOrDefault(analysis.measure(), "")))
			throw invalid("请选择可用的数值属性作为度量");
	}

	/**
	 * @return 从已有变量解析对象类型，不能通过客户端传入任意类型标识
	 */
	String source(WorkshopDefinitionDTO definition, WorkshopWidgetDTO widget) {
		if (widget.source().isEmpty())
			return "";
		return definition.variables()
			.stream()
			.filter(v -> v.id().equals(widget.source()) && "OBJECT_SET".equals(v.kind()))
			.map(WorkshopVariableDTO::typeId)
			.filter(id -> !id.isEmpty())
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
	 * @return 试算时核验当前对象可见性，绑定更新后不能沿用旧权限
	 */
	String checkFunction(AuthenticatedIdentity actor, WorkshopDefinitionDTO definition, WorkshopWidgetDTO widget,
			String typeId) {
		if (!typeId.isEmpty())
			this.workshopAccess.requireObjects(actor, false);
		return validateFunction(actor, definition, widget,
				typeId.isEmpty() ? Set.of() : visible(actor, typeId).keySet());
	}

	/**
	 * @return 固定函数签名的输出类型。动态属性在实际计算时再做类型检查。
	 */
	private String validateFunction(AuthenticatedIdentity actor, WorkshopDefinitionDTO definition,
			WorkshopWidgetDTO widget, Set<String> fields) {
		var constants = new HashMap<String, String>();
		widget.bindings().forEach((key, expression) -> {
			if (expression.startsWith("$field.")) {
				if (!fields.contains(expression.substring(7)))
					throw invalid("函数引用的对象属性不可用");
			}
			else
				constants.put(key, literal(definition, expression));
		});
		return this.functionRegistry.validateInputs(actor, widget.refId(), widget.version(), widget.bindings().keySet(),
				constants);
	}

	/**
	 * @return 仅支持字面值、标量变量及转义，不递归解释输入
	 */
	String literal(WorkshopDefinitionDTO definition, String expression) {
		if (expression.startsWith("$$"))
			return expression.substring(1);
		if (expression.startsWith("$var.")) {
			return definition.variables()
				.stream()
				.filter(v -> v.id().equals(expression.substring(5)) && !"OBJECT_SET".equals(v.kind())
						&& v.transform() == null)
				.map(WorkshopVariableDTO::value)
				.findFirst()
				.orElseThrow(() -> invalid("函数引用的标量变量不存在"));
		}
		if (expression.startsWith("$"))
			throw invalid("请检查参数来源，开头的美元符号需要以两个美元符号转义");
		return expression;
	}

	/**
	 * @return 不包含属性内容及计算值的绑定错误
	 */
	private BusinessException invalid(String message) {
		return new BusinessException(422, "WORKSHOP_BINDING_INVALID", message);
	}

}
