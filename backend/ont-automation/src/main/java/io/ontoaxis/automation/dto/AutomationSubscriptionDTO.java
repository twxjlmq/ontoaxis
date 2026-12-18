package io.ontoaxis.automation.dto;

import io.ontoaxis.core.security.identity.AuthenticatedIdentity;

/**
 * 轮询事务锁定的规则版本，游标仅随事件入队一并提交。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public record AutomationSubscriptionDTO(String id, long release, AuthenticatedIdentity actor,
		AutomationDefinitionDTO definition, long cursor) {
}
