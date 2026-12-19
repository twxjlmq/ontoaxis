package io.ontoaxis.object.service;

import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.object.dto.SavedObjectSetDTO;

/**
 * 在调用方授权入口核对集合、实例和类型的读取权限后，解析当前执行人的集合。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public interface SavedObjectSetReader {

	/**
	 * 发布前与删除互斥，需在发布事务内调用。
	 * @param actor 集合所属主体
	 * @param id 已存在的集合标识
	 */
	void reserve(AuthenticatedIdentity actor, String id);

	/**
	 * @param actor 本次执行人
	 * @param id 集合标识
	 * @param version 固定版本，交互浏览可传零读取最新版
	 * @return 经当前类型复核的查询，固定集合显式包含成员限制
	 */
	SavedObjectSetDTO detail(AuthenticatedIdentity actor, String id, long version);

}
