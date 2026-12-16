package io.ontoaxis.basic.repository;

import java.time.OffsetDateTime;

import io.ontoaxis.basic.audit.AuditCategory;
import io.ontoaxis.basic.dto.AuditEntryDTO;
import io.ontoaxis.core.dto.ChangeAuditLogDTO;
import io.ontoaxis.core.dto.UserDataScopeDTO;
import io.ontoaxis.core.pagination.AccessPage;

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

	/**
	 * 按服务端指定类别查询，不向上层传递原始快照。
	 * @param scope 已按当前操作解析的可信操作人范围
	 * @param category 类别
	 * @param query 搜索词
	 * @param start 起始时间
	 * @param end 结束时间
	 * @param page 页码
	 * @param pageSize 每页条数
	 * @return 当前页
	 */
	AccessPage<AuditEntryDTO> findEntries(UserDataScopeDTO scope, AuditCategory category, String query,
			OffsetDateTime start, OffsetDateTime end, int page, int pageSize);

}
