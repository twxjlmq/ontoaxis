package io.ontoaxis.workshop.service.impl;

import java.util.HashMap;
import java.util.Map;

import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.core.trace.ExecutionTracer;
import io.ontoaxis.core.util.SafeLogger;
import io.ontoaxis.logic.dto.LogicResultDTO;
import io.ontoaxis.logic.enums.LogicCaller;
import io.ontoaxis.logic.service.FunctionRegistry;
import io.ontoaxis.object.dto.ObjectQueryDTO;
import io.ontoaxis.object.service.ObjectPropertyReader;
import io.ontoaxis.workshop.dto.WorkshopAnalysisDTO;
import io.ontoaxis.workshop.dto.WorkshopFunctionResultDTO;
import io.ontoaxis.workshop.dto.WorkshopLayerDTO;
import io.ontoaxis.workshop.dto.WorkshopLayerFunctionDTO;
import io.ontoaxis.workshop.security.WorkshopAccess;
import org.springframework.stereotype.Service;

/**
 * 从当前应用快照解析组件绑定，选择对象只传标识，属性值由对象服务重新读取。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Service
public class WorkshopFunctionService {

	private static final SafeLogger LOG = SafeLogger.getLogger(WorkshopFunctionService.class);

	private final ExecutionTracer executionTracer;

	private final WorkshopAppService workshopAppService;

	private final WorkshopBindingService workshopBindingService;

	private final WorkshopAccess workshopAccess;

	private final FunctionRegistry functionRegistry;

	private final ObjectPropertyReader objectPropertyReader;

	/** 使用当前访问者的资源入口，不携带发布者权限。 */
	public WorkshopFunctionService(WorkshopAppService workshopAppService, WorkshopBindingService workshopBindingService,
			WorkshopAccess workshopAccess, FunctionRegistry functionRegistry, ObjectPropertyReader objectPropertyReader,
			ExecutionTracer executionTracer) {
		this.executionTracer = executionTracer;
		this.workshopAppService = workshopAppService;
		this.workshopBindingService = workshopBindingService;
		this.workshopAccess = workshopAccess;
		this.functionRegistry = functionRegistry;
		this.objectPropertyReader = objectPropertyReader;
	}

	/**
	 * @param actor 执行人
	 * @param appId 应用标识
	 * @param release 应用发布号，零表示已保存草稿
	 * @param version 打开页面时的应用工作版本
	 * @param widgetId 组件标识
	 * @param objectId 可选的已选对象标识
	 * @param layer 图层序号，从零开始。普通函数组件不指定
	 * @param queries 按应用变量标识提供的集合查询
	 * @return 固定版本的函数结果。发布切换期间拒绝来自旧页面的调用。
	 */
	public WorkshopFunctionResultDTO execute(AuthenticatedIdentity actor, String appId, long release, long version,
			String widgetId, String objectId, Integer layer, Map<String, ObjectQueryDTO> queries) {

		if (release == 0)
			this.workshopAccess.requireDraft(actor);
		var app = release == 0 ? this.workshopAppService.detail(actor, appId, 0)
				: this.workshopAppService.loadPublishedApp(actor, appId);
		if (app.summary().version() != version || (release != 0 && app.summary().release() != release)) {
			LOG.warn("Workshop 应用发布版本已变化 appId={} release={}", appId, release);
			throw new BusinessException(409, "WORKSHOP_RELEASE_CHANGED", "应用版本已变化，请刷新后再执行");
		}
		var definition = app.definition();
		var widget = definition.pages()
			.stream()
			.flatMap(page -> page.sections().stream())
			.flatMap(section -> section.widgets().stream())
			.filter(item -> item.id().equals(widgetId) && (layer == null ? "FUNCTION" : "XY").equals(item.kind()))
			.findFirst()
			.orElseThrow(this::missing);
		String source = widget.source();
		WorkshopLayerFunctionDTO function;
		if (layer == null) {
			function = WorkshopLayerFunctionDTO.fromWidget(widget);
		}
		else {
			WorkshopAnalysisDTO analysis = widget.analysis();
			if (analysis == null || layer < 0 || layer > analysis.layers().size())
				throw missing();
			if (layer == 0) {
				function = analysis.function();
			}
			else {
				WorkshopLayerDTO extra = analysis.layers().get(layer - 1);
				function = extra.function();
				source = extra.source();
			}
			if (function == null)
				throw missing();
		}
		String typeId = this.workshopBindingService.optionalSource(definition, source);
		String type = this.workshopBindingService.checkFunction(actor, definition, function, typeId, layer != null);
		if (layer == null)
			this.workshopBindingService.validateOutput(definition, widget, type);
		var sets = WorkshopSetQueries.resolve(definition, function.bindings(), queries,
				variable -> this.workshopBindingService.savedQuery(actor, variable));
		Map<String, String> fields = Map.of();
		if (function.bindings().values().stream().anyMatch(value -> value.startsWith("$field."))) {
			if (objectId.isBlank())
				throw new BusinessException(422, "WORKSHOP_ROW_REQUIRED", "请先选择对象");
			fields = this.objectPropertyReader.visibleProperties(actor, typeId, objectId);
		}
		Map<String, String> inputs = new HashMap<>();
		for (Map.Entry<String, String> entry : function.bindings().entrySet()) {
			if (sets.containsKey(entry.getKey()))
				continue;
			String expression = entry.getValue();
			String value = expression.startsWith("$field.") ? fields.get(expression.substring(7))
					: this.workshopBindingService.literal(definition, expression);
			if (value == null)
				throw new BusinessException(422, "WORKSHOP_FIELD_MISSING", "所选对象缺少函数所需的属性值");
			inputs.put(entry.getKey(), value);
		}
		LOG.debug("执行 Workshop 函数 appId={} release={} widget={} layer={} inputs={} sets={}", appId, release, widgetId,
				layer, inputs.size(), sets.size());
		LogicResultDTO result = this.executionTracer.call(actor, "WORKSHOP", app.summary().id(), release, "",
				() -> this.functionRegistry.execute(actor, function.refId(), function.version(), inputs,
						LogicCaller.WORKSHOP, sets));
		LOG.info("Workshop 函数执行完成 appId={} widget={} layer={} runId={}", appId, widgetId, layer, result.run().id());
		return new WorkshopFunctionResultDTO(result.value(), type);
	}

	/**
	 * @return 应用中没有可用的组件或图层绑定
	 */
	private BusinessException missing() {
		return new BusinessException(404, "WORKSHOP_FUNCTION_MISSING", "找不到可用的函数组件或图层");
	}

}
