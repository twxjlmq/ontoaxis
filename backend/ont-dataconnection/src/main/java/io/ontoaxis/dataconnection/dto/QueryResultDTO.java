package io.ontoaxis.dataconnection.dto;

import java.util.List;

/**
 * 临时查询结果，每行保留数据库空值，超限时不报告为完整批次。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public record QueryResultDTO(List<List<String>> rows, boolean truncated) {
	@Override
	public String toString() {
		return "QueryResultDTO[rows=" + rows.size() + ", truncated=" + truncated + "]";
	}
}
