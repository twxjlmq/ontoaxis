package io.ontoaxis.object.service;

import java.util.Map;

import io.ontoaxis.core.security.identity.AuthenticatedIdentity;

/**
 * 在调用方已校验对象读取权限后，按当前主体和对象类型读取单个实例的可见值。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public interface ObjectPropertyReader {

	/**
	 * @param actor 当前执行身份
	 * @param typeId 对象类型标识
	 * @param id 所选实例标识
	 * @return 仅包含当前模型允许显示的属性值，不返回来源和历史记录
	 */
	Map<String, String> visibleProperties(AuthenticatedIdentity actor, String typeId, String id);

}
