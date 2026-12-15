package io.ontoaxis.basic.service;

import io.ontoaxis.basic.dto.DirectoryDetailDTO;
import io.ontoaxis.basic.dto.WriteMetadataDTO;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;

/**
 * 本地身份访问和个人时区管理。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public interface IdentityAccessService {

	/**
	 * 实时查询身份、直属群组和授权来源。
	 * @param subject 用户标识
	 * @return 用户详情
	 */
	DirectoryDetailDTO detail(String subject);

	/**
	 * 切换本地访问，管理员角色锁与成员分配共享。
	 * @param target 已核验的目标用户
	 * @param suspended 是否暂停
	 * @param version 访问状态版本
	 * @param metadata 可信操作人及目标版本
	 */
	void changeAccess(AuthenticatedIdentity target, boolean suspended, long version, WriteMetadataDTO metadata);

	/**
	 * 读取个人时区。
	 * @param identity 当前身份
	 * @return 时区或跟随设备的空字符串
	 */
	String timeZone(AuthenticatedIdentity identity);

	/**
	 * 仅允许保存当前用户的有效时区。
	 * @param identity 当前身份
	 * @param timeZone 时区，空字符串跟随设备
	 */
	void saveTimeZone(AuthenticatedIdentity identity, String timeZone);

}
