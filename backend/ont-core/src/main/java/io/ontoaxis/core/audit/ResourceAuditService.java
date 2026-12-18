package io.ontoaxis.core.audit;

import io.ontoaxis.core.dto.ChangeAuditLogDTO;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.core.util.SafeLogger;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;

/**
 * 通过统一变更事件提交普通业务资源的操作事实，不复制业务内容。事务提交后由审计模块记录。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Component
public final class ResourceAuditService {

	private static final SafeLogger logger = SafeLogger.getLogger(ResourceAuditService.class);

	private final ApplicationEventPublisher publisher;

	/**
	 * @param publisher Spring 事务事件发布入口
	 */
	public ResourceAuditService(ApplicationEventPublisher publisher) {
		this.publisher = publisher;
	}

	/**
	 * @param actor 业务入口验证的操作者，后台自动运行单独记录执行事实
	 * @param resource 固定资源编码
	 * @param id 变更成功的资源标识
	 * @param action 固定操作编码
	 */
	public void record(AuthenticatedIdentity actor, String resource, String id, String action) {
		if (actor == null)
			return;
		try {
			this.publisher.publishEvent(new ChangeAuditLogDTO(resource, id, action, actor, resource + " " + action,
					null, null, null, null));
		}
		catch (RuntimeException exception) {
			logger.warn("资源审计发布失败 resource={} action={} exception={}", resource, action, exception);
		}
	}

}
