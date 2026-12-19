package io.ontoaxis.logic.service;

import java.util.Set;
import io.ontoaxis.core.pagination.AccessPage;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.logic.dto.LogicDetailDTO;
import io.ontoaxis.logic.dto.LogicSummaryDTO;

/**
 * 在调用方检查读取权限后，按负责人范围核对函数引用。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public interface LogicCatalogReader {

	/**
	 * @param actor 可信身份
	 * @param id 函数标识
	 * @return 当前身份可访问的函数信息
	 */
	LogicSummaryDTO summary(AuthenticatedIdentity actor, String id);

	/**
	 * @param actor 读取身份
	 * @param id 函数标识
	 * @param release 指定版本，零为草稿
	 * @return 对应的定义及签名
	 */
	LogicDetailDTO detail(AuthenticatedIdentity actor, String id, long release);

	/**
	 * 只搜索发布快照的名称和编码，草稿及对象集合签名不进入结果。
	 * @param actor 当前执行人
	 * @param query 名称或编码
	 * @param versions 允许的「函数标识:发布序号」，空集合不授权，个人调用传 null
	 * @param page 从一开始的页码
	 * @param size 单页条数
	 * @return 可调用的标量函数及总量
	 */
	AccessPage<LogicSummaryDTO> publishedScalars(AuthenticatedIdentity actor, String query, Set<String> versions,
			int page, int size);

}
