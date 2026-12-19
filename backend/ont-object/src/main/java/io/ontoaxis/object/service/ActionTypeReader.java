package io.ontoaxis.object.service;

import io.ontoaxis.core.pagination.AccessPage;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.object.dto.ActionTypeDTO;

/**
 * 在调用方检查读取权限后，按负责人范围核对动作类型引用。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public interface ActionTypeReader {

	/**
	 * @param actor 可信身份
	 * @param id 动作类型标识
	 * @param release 零表示当前版本，正数指定历史版本
	 * @return 当前身份可访问的动作类型信息
	 */
	ActionTypeDTO detail(AuthenticatedIdentity actor, String id, long release);

	/**
	 * 已启用且两端允许写入的动作，不检索条件、参数值或审批人。
	 * @param actor 当前负责人
	 * @param query 名称或编码
	 * @param page 从一开始的页码
	 * @param size 单页条数
	 * @return 可供预检的动作及总量，执行仍须独立检查
	 */
	default AccessPage<ActionTypeDTO> available(AuthenticatedIdentity actor, String query, int page, int size) {
		return available(actor, query, "", page, size);
	}

	/**
	 * 在分页前检查针对对象及关联两端的操作、属性和条件权限。
	 * @param actor 调用主体
	 * @param query 名称或编码
	 * @param typeId 限定动作源类型，空串不限
	 * @param page 页码
	 * @param size 每页条数
	 * @return 当前可发起动作
	 */
	AccessPage<ActionTypeDTO> available(AuthenticatedIdentity actor, String query, String typeId, int page, int size);

	/**
	 * @param actor 调用主体
	 * @param id 动作标识
	 * @param release 必须为零或当前版本
	 * @return 当前可发起的动作，受保护类型的内部规则不会返回
	 */
	ActionTypeDTO availableDetail(AuthenticatedIdentity actor, String id, long release);

}
