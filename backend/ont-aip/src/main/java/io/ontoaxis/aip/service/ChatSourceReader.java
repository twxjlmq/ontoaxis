package io.ontoaxis.aip.service;

import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.wiki.dto.WikiSourceDTO;

/**
 * 供 Wiki 来源适配器读取已授权的消息。返回值仅能在逐项复核其依据后使用。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public interface ChatSourceReader {

	/**
	 * @param actor 当前主体
	 * @param messageId 已落库的消息标识
	 * @return 本人消息摘录及全部依赖的知识版本
	 */
	WikiSourceDTO read(AuthenticatedIdentity actor, String messageId);

}
