package io.ontoaxis.workshop.service.impl;

import java.util.function.Supplier;

import io.ontoaxis.core.dto.ComponentOriginDTO;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.core.service.ComponentExecution;
import io.ontoaxis.core.trace.ExecutionTracer;
import io.ontoaxis.core.util.SafeLogger;
import io.ontoaxis.workshop.security.WorkshopAccess;
import org.springframework.stereotype.Service;

/**
 * 组件由浏览器跨模块调用，先按当前执行人读取最新发布快照，再由服务器创建应用追踪段。 不让读取应用的事务覆盖动作提交或助手流式执行。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Service
public class WorkshopComponentExecution implements ComponentExecution {

	private static final SafeLogger LOG = SafeLogger.getLogger(WorkshopComponentExecution.class);

	private final WorkshopAccess workshopAccess;

	private final WorkshopAppService workshopAppService;

	private final ExecutionTracer executionTracer;

	/**
	 * @param workshopAccess 应用运行权限
	 * @param workshopAppService 当前发布快照
	 * @param executionTracer 跨资源执行追踪
	 */
	public WorkshopComponentExecution(WorkshopAccess workshopAccess, WorkshopAppService workshopAppService,
			ExecutionTracer executionTracer) {
		this.workshopAccess = workshopAccess;
		this.workshopAppService = workshopAppService;
		this.executionTracer = executionTracer;
	}

	@Override
	public <T> T call(AuthenticatedIdentity actor, ComponentOriginDTO origin, String kind, String resourceId,
			long version, Supplier<T> work) {
		if (origin == null)
			return work.get();
		this.workshopAccess.requireRun(actor);
		var app = this.workshopAppService.loadPublishedApp(actor, origin.appId());
		var summary = app.summary();
		boolean matches = summary.release() == origin.release() && version > 0
				&& app.definition()
					.pages()
					.stream()
					.flatMap(page -> page.sections().stream())
					.flatMap(section -> section.widgets().stream())
					.anyMatch(item -> item.id().equals(origin.widgetId()) && kind.equals(item.kind())
							&& item.refId().equalsIgnoreCase(resourceId) && item.version() == version);
		if (!matches) {
			LOG.warn("Workshop 组件调用与当前发布绑定不符 appId={} release={} kind={}", summary.id(), origin.release(), kind);
			throw new BusinessException(409, "WORKSHOP_BINDING_CHANGED", "应用发布版本或组件绑定已变化，请刷新应用后重试");
		}
		LOG.debug("已核对 Workshop 组件调用 appId={} release={} widget={} kind={}", summary.id(), summary.release(),
				origin.widgetId(), kind);
		return this.executionTracer.call(actor, "WORKSHOP", summary.id(), summary.release(), "", work);
	}

}
