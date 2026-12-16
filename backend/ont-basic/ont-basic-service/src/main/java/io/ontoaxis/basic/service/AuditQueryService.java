package io.ontoaxis.basic.service;

import java.time.OffsetDateTime;

import io.ontoaxis.basic.audit.AuditCategory;
import io.ontoaxis.basic.dto.AuditEntryDTO;
import io.ontoaxis.core.dto.UserDataScopeDTO;
import io.ontoaxis.core.pagination.AccessPage;

/**
 * 分类查询管理和会话审计。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public interface AuditQueryService {

	/**
	 * 分页读取指定类别的白名单字段。
	 * @param scope 已按当前操作解析的可信操作人范围
	 * @param category 日志类别
	 * @param query 搜索词
	 * @param start 起始时间，含
	 * @param end 结束时间，不含
	 * @param page 页码
	 * @param pageSize 每页条数
	 * @return 审计页
	 */
	AccessPage<AuditEntryDTO> findEntries(UserDataScopeDTO scope, AuditCategory category, String query,
			OffsetDateTime start, OffsetDateTime end, int page, int pageSize);

}
