package io.ontoaxis.object.service;

import java.util.Set;
import io.ontoaxis.core.pagination.AccessPage;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.object.dto.LinkTypeDTO;

/**
 * 在调用方检查读取权限后，按负责人范围核对关联类型引用。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public interface LinkTypeReader {

	/**
	 * @param actor 可信身份
	 * @param id 关联类型标识
	 * @param release 零表示当前版本，正数指定历史版本
	 * @return 当前身份可访问的关联类型信息
	 */
	LinkTypeDTO detail(AuthenticatedIdentity actor, String id, long release);

	/**
	 * 按指定对象类型查询可浏览的关联，先检查两端类型再分页。
	 * @param actor 当前执行人
	 * @param typeId 指定端点类型
	 * @param linkIds 允许的关联类型，个人调用传 null
	 * @param objectTypes 允许的对象类型，个人调用传 null
	 * @param page 从一开始的页码
	 * @param size 单页条数
	 * @return 可见的关联目录及总量
	 */
	AccessPage<LinkTypeDTO> browse(AuthenticatedIdentity actor, String typeId, Set<String> linkIds,
			Set<String> objectTypes, int page, int size);

}
