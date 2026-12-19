package io.ontoaxis.object.service;

import io.ontoaxis.core.pagination.AccessPage;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.object.dto.ObjectInstanceDTO;
import io.ontoaxis.object.dto.ObjectQueryDTO;

/**
 * 按对象浏览器规则校验查询，返回当前执行人可见的对象分页。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public interface ObjectInstanceReader {

	/**
	 * @param actor 当前执行人
	 * @param typeId 对象类型标识
	 * @param query 浏览器筛选条件和分页
	 * @return 可见结果
	 */
	AccessPage<ObjectInstanceDTO> query(AuthenticatedIdentity actor, String typeId, ObjectQueryDTO query);

}
