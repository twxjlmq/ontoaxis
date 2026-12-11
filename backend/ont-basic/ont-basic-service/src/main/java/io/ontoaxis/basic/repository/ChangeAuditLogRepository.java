package io.ontoaxis.basic.repository;

import io.ontoaxis.core.dto.ChangeAuditLogDTO;

/**
 * 统一管理操作审计的事务持久化契约。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public interface ChangeAuditLogRepository {

	/**
	 * 保存成功操作及已验证的JSON对象快照。
	 * @param audit 操作元信息
	 * @param previousJson 变更前JSON，可为空
	 * @param resultingJson 变更后JSON，可为空
	 */
	void insertChangeLog(ChangeAuditLogDTO audit, String previousJson, String resultingJson);

}
