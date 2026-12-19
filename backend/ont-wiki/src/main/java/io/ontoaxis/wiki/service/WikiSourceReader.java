package io.ontoaxis.wiki.service;

import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.wiki.dto.WikiSourceDTO;

/**
 * 各业务域按当下权限返回已提交、版本稳定的来源。Wiki 负责再次校验知识依赖。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public interface WikiSourceReader {

	/**
	 * @param actor 当前主体
	 * @param kind 来源类型
	 * @param sourceId 消息或执行记录标识
	 * @return 授权后的受限摘录及固定依据
	 */
	WikiSourceDTO read(AuthenticatedIdentity actor, String kind, String sourceId);

}
