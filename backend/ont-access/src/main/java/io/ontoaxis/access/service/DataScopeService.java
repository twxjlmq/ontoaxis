package io.ontoaxis.access.service;

import io.ontoaxis.platform.dto.ResolvedDataScopeDTO;

/**
 * 按当前可信身份及具体操作解析数据范围，不允许客户端提交任意主体覆盖当前人。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public interface DataScopeService {

	/**
	 * 解析某一操作的范围。
	 * @param permissionCode 已声明功能权限
	 * @return 已按授予该操作的有效角色合并的范围
	 */
	ResolvedDataScopeDTO resolveCurrentScope(String permissionCode);

}
