package io.ontoaxis.core.service;

import java.util.List;
import java.util.Set;

import io.ontoaxis.core.dto.LineageNodeDTO;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;

/**
 * 各模块仅返回本域有权访问的资源事实，组合方在投递前再次检查边的两端。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public interface LineageProvider {

	/**
	 * @param actor 当前可信身份
	 * @param permissions 同一次请求的有效功能权限
	 * @param limit 本模块最多返回的记录数
	 * @return 调用者可见的资源与依赖
	 */
	List<LineageNodeDTO> nodes(AuthenticatedIdentity actor, Set<String> permissions, int limit);

}
