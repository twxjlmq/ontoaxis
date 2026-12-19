package io.ontoaxis.object.service;

import io.ontoaxis.core.pagination.AccessPage;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.object.dto.LinkInstanceDTO;

/**
 * 仅在当前执行人可见的对象和关联范围内分页读取关系。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public interface LinkInstanceReader {

	/**
	 * @param actor 当前执行人
	 * @param typeId 关联类型标识
	 * @param objectId 筛选端点，为空时按关联类型查询
	 * @param outgoingOnly 是否只查出边
	 * @param history 是否包含历史关系
	 * @param page 从一开始的页码
	 * @param size 每页条数
	 * @return 可见结果
	 */
	AccessPage<LinkInstanceDTO> instances(AuthenticatedIdentity actor, String typeId, String objectId,
			boolean outgoingOnly, boolean history, int page, int size);

}
