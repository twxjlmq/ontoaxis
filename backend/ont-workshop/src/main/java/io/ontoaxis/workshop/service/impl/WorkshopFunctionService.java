package io.ontoaxis.workshop.service.impl;

import java.util.HashMap;
import java.util.Map;

import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.core.util.SafeLogger;
import io.ontoaxis.logic.enums.LogicCaller;
import io.ontoaxis.logic.service.FunctionRegistry;
import io.ontoaxis.object.service.ObjectPropertyReader;
import io.ontoaxis.workshop.dto.WorkshopFunctionResultDTO;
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

	private final WorkshopAppService workshopAppService;

	private final WorkshopBindingService workshopBindingService;

	private final WorkshopAccess workshopAccess;

	private final FunctionRegistry functionRegistry;

	private final ObjectPropertyReader objectPropertyReader;

	/** 使用当前访问者的资源入口，不携带发布者权限。 */
	public WorkshopFunctionService(WorkshopAppService workshopAppService, WorkshopBindingService workshopBindingService,
			WorkshopAccess workshopAccess, FunctionRegistry functionRegistry,
			ObjectPropertyReader objectPropertyReader) {
		this.workshopAppService = workshopAppService;
		this.workshopBindingService = workshopBindingService;
		this.workshopAccess = workshopAccess;
		this.functionRegistry = functionRegistry;
		this.objectPropertyReader = objectPropertyReader;
	}

	/**
	 * @return 固定版本的函数结果。发布切换期间拒绝来自旧页面的调用。
	 */
	public WorkshopFunctionResultDTO execute(AuthenticatedIdentity actor, String appId, long release, long version,
			String widgetId, String objectId) {
		if (release == 0)
			this.workshopAccess.requireDraft(actor);
		var app = release == 0 ? this.workshopAppService.detail(actor, appId, 0)
				: this.workshopAppService.run(actor, appId);
		if (app.summary().version() != version || (release != 0 && app.summary().release() != release)) {
			LOG.warn("Workshop 应用发布版本已变化 appId={} release={}", appId, release);
			throw new BusinessException(409, "WORKSHOP_RELEASE_CHANGED", "应用版本已变化，请刷新后再执行");
		}
		var definition = app.definition();
		var widget = definition.pages()
			.stream()
			.flatMap(page -> page.sections().stream())
			.flatMap(section -> section.widgets().stream())
			.filter(item -> item.id().equals(widgetId) && "FUNCTION".equals(item.kind()))
			.findFirst()
			.orElseThrow(() -> new BusinessException(404, "WORKSHOP_FUNCTION_MISSING", "找不到可用的函数组件"));
		String typeId = this.workshopBindingService.source(definition, widget);
		String type = this.workshopBindingService.checkFunction(actor, definition, widget, typeId);
		Map<String, String> fields = Map.of();
		if (widget.bindings().values().stream().anyMatch(value -> value.startsWith("$field."))) {
			if (objectId.isBlank())
				throw new BusinessException(422, "WORKSHOP_ROW_REQUIRED", "请先选择对象");
			fields = this.objectPropertyReader.visibleProperties(actor, typeId, objectId);
		}
		Map<String, String> inputs = new HashMap<>();
		for (var entry : widget.bindings().entrySet()) {
			String expression = entry.getValue();
			String value = expression.startsWith("$field.") ? fields.get(expression.substring(7))
					: this.workshopBindingService.literal(definition, expression);
			if (value == null)
				throw new BusinessException(422, "WORKSHOP_FIELD_MISSING", "所选对象缺少函数所需的属性值");
			inputs.put(entry.getKey(), value);
		}
		LOG.debug("执行 Workshop 函数组件 appId={} release={} widget={} inputs={}", appId, release, widgetId, inputs.size());
		var result = this.functionRegistry.execute(actor, widget.refId(), widget.version(), inputs,
				LogicCaller.WORKSHOP);
		LOG.info("Workshop 函数执行完成 appId={} widget={} runId={}", appId, widgetId, result.run().id());
		return new WorkshopFunctionResultDTO(result.value(), type);
	}

}
