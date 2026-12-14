package io.ontoaxis.core.dto;

import io.ontoaxis.core.security.identity.AuthenticatedIdentity;

/**
 * 承载本次入口拦截后可信审计元数据及目标版本，不绑定客户端请求。
 *
 * @param actor 拦截阶段取得的可信审计身份
 * @param targetId 已检查的目标标识，无目标时为空
 * @param targetVersion 入口读取的目标版本，无目标时为空
 * @param scopeEditable 当前入口对范围配置的可编辑结论
 * @author 乌草坡
 * @since 0.1.0
 */
public record AuthorizationMetadataDTO(AuthenticatedIdentity actor, String targetId, Long targetVersion,
		boolean scopeEditable) {
}
