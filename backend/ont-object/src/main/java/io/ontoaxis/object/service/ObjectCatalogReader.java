package io.ontoaxis.object.service;

import io.ontoaxis.core.pagination.AccessPage;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.object.dto.ObjectTypeSummaryDTO;
import io.ontoaxis.object.dto.VisiblePropertyDTO;

/**
 * 按对象浏览器的可见范围发现类型及可查询属性。调用入口须同时核验类型和实例读取权限。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public interface ObjectCatalogReader {

	/**
	 * @param actor 调用身份
	 * @param keyword 类型名称或编码
	 * @param page 页码
	 * @param size 每页条数
	 * @return 可浏览类型
	 */
	AccessPage<ObjectTypeSummaryDTO> types(AuthenticatedIdentity actor, String keyword, int page, int size);

	/**
	 * @param actor 调用身份
	 * @param typeId 可浏览的类型
	 * @param page 页码
	 * @param size 每页条数
	 * @return 当前类型可见属性，不含来源、默认值及引用目标
	 */
	AccessPage<VisiblePropertyDTO> properties(AuthenticatedIdentity actor, String typeId, int page, int size);

}
