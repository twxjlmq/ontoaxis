package io.ontoaxis.object.service;

import java.util.List;

import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.object.dto.ObjectFilterDTO;

/**
 * 在对象浏览器的可见范围内校验并统计集合，不向调用模块暴露实例内容。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public interface ObjectSetReader {

	/**
	 * 仅校验类型和筛选条件，不扫描实例。
	 * @param actor 执行身份
	 * @param typeId 对象类型标识
	 * @param filters 同时满足的筛选条件，空列表表示全部
	 */
	void validateFilters(AuthenticatedIdentity actor, String typeId, List<ObjectFilterDTO> filters);

	/**
	 * 按取样时的可见范围重新校验条件并统计集合。
	 * @param actor 执行身份
	 * @param typeId 对象类型标识
	 * @param filters 同时满足的筛选条件，空列表表示全部
	 * @return 满足条件且未删除的实例数
	 */
	long count(AuthenticatedIdentity actor, String typeId, List<ObjectFilterDTO> filters);

}
