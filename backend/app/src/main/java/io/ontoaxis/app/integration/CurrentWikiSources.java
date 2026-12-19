package io.ontoaxis.app.integration;

import java.util.List;
import java.util.Set;
import java.util.TreeSet;

import io.ontoaxis.aip.service.ChatSourceReader;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.security.authorization.AuthorizationService;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.core.util.SafeLogger;
import io.ontoaxis.logic.service.LogicRunReader;
import io.ontoaxis.object.service.ActionExecutionService;
import io.ontoaxis.wiki.dto.WikiSourceDTO;
import io.ontoaxis.wiki.service.WikiSourceReader;

import org.springframework.stereotype.Component;

/**
 * 在应用层组合现有业务入口。Wiki 只接收有权复核的运行摘要，不复制对象属性值或函数参数。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Component
public class CurrentWikiSources implements WikiSourceReader {

	private static final SafeLogger LOG = SafeLogger.getLogger(CurrentWikiSources.class);

	private static final Set<String> ACTION_READ = Set.of("object:action:read", "object:type:read",
			"object:instance:read", "object:link:read");

	private final AuthorizationService authorizationService;

	private final ChatSourceReader chatSourceReader;

	private final ActionExecutionService actionExecutionService;

	private final LogicRunReader logicRunReader;

	/**
	 * @param authorizationService 当前请求授权
	 * @param chatSourceReader 原始消息及引用版本
	 * @param actionExecutionService 本人动作历史
	 * @param logicRunReader 已发布函数的执行记录
	 */
	public CurrentWikiSources(AuthorizationService authorizationService, ChatSourceReader chatSourceReader,
			ActionExecutionService actionExecutionService, LogicRunReader logicRunReader) {
		this.authorizationService = authorizationService;
		this.chatSourceReader = chatSourceReader;
		this.actionExecutionService = actionExecutionService;
		this.logicRunReader = logicRunReader;
	}

	@Override
	public WikiSourceDTO read(AuthenticatedIdentity actor, String kind, String sourceId) {
		var grant = this.authorizationService.currentAuthorization();
		if (!grant.identity().issuer().equals(actor.issuer()) || !grant.identity().subject().equals(actor.subject()))
			throw unavailable();
		LOG.trace("复核知识来源 kind={}", kind);
		var permissions = grant.permissions();
		return switch (kind) {
			case "CHAT" -> {
				if (!permissions.contains("aip:chat:read"))
					throw unavailable();
				yield this.chatSourceReader.read(actor, sourceId);
			}
			case "ACTION" -> {
				if (!permissions.containsAll(ACTION_READ))
					throw unavailable();
				var run = this.actionExecutionService.detail(actor, sourceId);
				if (!"SUCCEEDED".equals(run.status()) || run.result() == null)
					throw unavailable();
				var result = run.result();
				var keys = new TreeSet<>(result.before().keySet());
				keys.addAll(result.after().keySet());
				keys.removeIf(key -> java.util.Objects.equals(result.before().get(key), result.after().get(key)));
				String excerpt = "已完成动作「%s」第 %d 版。变更属性数 %d。%s".formatted(run.name(), run.version(), keys.size(),
						result.linkId() == null || result.linkId().isBlank() ? "" : "涉及关联变更。");
				yield new WikiSourceDTO(excerpt, run.version(), List.of());
			}
			case "LOGIC" -> {
				if (!permissions.contains("logic:function:read"))
					throw unavailable();
				var run = this.logicRunReader.detail(actor, sourceId);
				if (!"EXECUTE".equals(run.mode()) || run.release() < 1 || !"SUCCEEDED".equals(run.status()))
					throw unavailable();
				String excerpt = "函数 %s 第 %d 个发布版本由 %s 调用，执行成功。运行记录仅保存摘要，请补充分析结论。".formatted(run.functionId(),
						run.release(), run.caller());
				yield new WikiSourceDTO(excerpt, run.release(), List.of());
			}
			default -> throw unavailable();
		};
	}

	/**
	 * @return 隐藏不存在、未完成和无权访问状态之间的差异
	 */
	private BusinessException unavailable() {
		LOG.debug("知识来源不可用或尚未完成");
		return new BusinessException(404, "WIKI_SOURCE_UNAVAILABLE", "知识来源不可用");
	}

}
