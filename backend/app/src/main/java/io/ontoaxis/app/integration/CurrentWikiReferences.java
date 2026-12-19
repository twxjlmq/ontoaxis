package io.ontoaxis.app.integration;

import java.util.Set;

import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.security.authorization.AuthorizationService;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.core.util.SafeLogger;
import io.ontoaxis.logic.service.LogicCatalogReader;
import io.ontoaxis.object.service.ActionTypeReader;
import io.ontoaxis.object.service.LinkTypeReader;
import io.ontoaxis.object.service.ObjectEventFeed;
import io.ontoaxis.wiki.dto.WikiReferenceDTO;
import io.ontoaxis.wiki.service.WikiReferenceResolver;

import org.springframework.stereotype.Component;

/**
 * 按当前访问者检查知识所依赖的业务定义，不将资源标识当作访问凭据。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Component
public class CurrentWikiReferences implements WikiReferenceResolver {

	private static final SafeLogger LOG = SafeLogger.getLogger(CurrentWikiReferences.class);

	private final AuthorizationService authorizationService;

	private final ObjectEventFeed objectEventFeed;

	private final LinkTypeReader linkTypeReader;

	private final ActionTypeReader actionTypeReader;

	private final LogicCatalogReader logicCatalogReader;

	/**
	 * @param authorizationService 当前请求权限
	 * @param objectEventFeed 可见的发布属性
	 * @param linkTypeReader 关联定义
	 * @param actionTypeReader 动作定义
	 * @param logicCatalogReader 函数版本
	 */
	public CurrentWikiReferences(AuthorizationService authorizationService, ObjectEventFeed objectEventFeed,
			LinkTypeReader linkTypeReader, ActionTypeReader actionTypeReader, LogicCatalogReader logicCatalogReader) {
		this.authorizationService = authorizationService;
		this.objectEventFeed = objectEventFeed;
		this.linkTypeReader = linkTypeReader;
		this.actionTypeReader = actionTypeReader;
		this.logicCatalogReader = logicCatalogReader;
	}

	@Override
	public boolean canRead(AuthenticatedIdentity actor, WikiReferenceDTO reference) {
		var grant = this.authorizationService.currentAuthorization();
		if (!actor.issuer().equals(grant.identity().issuer()) || !actor.subject().equals(grant.identity().subject()))
			return false;
		String id = reference.refId();
		var permissions = grant.permissions();
		boolean links = permissions.containsAll(Set.of("object:type:read", "object:instance:read", "object:link:read"));
		try {
			return switch (reference.kind()) {
				case "OBJECT" ->
					permissions.contains("object:type:read") && !this.objectEventFeed.properties(actor, id).isEmpty();
				case "PROPERTY" -> permissions.contains("object:type:read")
						&& this.objectEventFeed.properties(actor, id).contains(reference.property());
				case "LINK" -> links && this.linkTypeReader.detail(actor, id, 0).version() > 0;
				case "ACTION" -> links && permissions.contains("object:action:read")
						&& this.actionTypeReader.detail(actor, id, 0).version() > 0;
				case "FUNCTION" -> permissions.contains("logic:function:read")
						&& this.logicCatalogReader.summary(actor, id).release() > 0;
				default -> false;
			};
		}
		catch (BusinessException ex) {
			if (ex.status() != 403 && ex.status() != 404)
				throw ex;
			LOG.debug("知识引用不可用 kind={} code={}", reference.kind(), ex.code());
			return false;
		}
	}

}
