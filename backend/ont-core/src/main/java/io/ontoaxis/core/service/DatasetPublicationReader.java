package io.ontoaxis.core.service;

import io.ontoaxis.core.security.identity.AuthenticatedIdentity;

/**
 * 按可见数据集读取已提交的连续发布修订号。回切及编辑元数据不会创建修订。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public interface DatasetPublicationReader {

	/**
	 * @param actor 负责人
	 * @param id 数据集标识
	 * @return 最新已发布修订号
	 */
	long latest(AuthenticatedIdentity actor, String id);

}
