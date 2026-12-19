package io.ontoaxis.object.service;

import java.util.Map;
import java.util.List;
import java.util.Set;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.object.dto.ObjectChangeDTO;

/**
 * 按负责人和类型查询对象提交序列，消费进度由调用模块独立管理。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public interface ObjectEventFeed {

	/**
	 * @param actor 已通过功能授权的执行人
	 * @param typeId 类型标识
	 * @return 未记录来源行的旧计算结果是否必须拒绝或重新取样
	 */
	boolean restrictedHistory(AuthenticatedIdentity actor, String typeId);

	/**
	 * @param actor 当前执行人
	 * @param typeId 触发器绑定类型
	 * @param id 已采样的成员标识
	 * @param version 成员命中版本
	 * @return 可访问成员在采样时的可见属性，已删除成员不再返回原属性
	 */
	Map<String, String> sampledFields(AuthenticatedIdentity actor, String typeId, String id, long version);

	/**
	 * @return 可用的已发布属性编码
	 */
	default Set<String> properties(AuthenticatedIdentity actor, String typeId) {
		return propertyTypes(actor, typeId).keySet();
	}

	/**
	 * @return 当前主体可见且已发布的属性编码及其类型
	 */
	Map<String, String> propertyTypes(AuthenticatedIdentity actor, String typeId);

	/**
	 * @return 当前已提交水位，与图投影确认位置无关
	 */
	long head(AuthenticatedIdentity actor, String typeId);

	/**
	 * @return 游标之后有序的事件序号，latest 为真时仅返回最近一次
	 */
	List<ObjectChangeDTO> positions(AuthenticatedIdentity actor, String typeId, String kind, long cursor, int limit,
			boolean latest);

	/**
	 * @return 指定事件及其相邻的前一版本
	 */
	ObjectChangeDTO change(AuthenticatedIdentity actor, String typeId, long position);

}
