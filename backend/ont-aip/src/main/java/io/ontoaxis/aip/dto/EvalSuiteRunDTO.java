package io.ontoaxis.aip.dto;

import java.util.List;
import java.time.Instant;
import io.ontoaxis.core.dto.RecordAuditDTO;

/**
 * 一次选定目标与用例范围的执行记录。
 *
 * @param id 运行标识
 * @param version 套件修订号
 * @param startedAt 开始时间
 * @param results 按目标、用例和迭代排列的结果
 * @param audit 创建记录
 * @author 乌草坡
 * @since 0.1.0
 */
public record EvalSuiteRunDTO(String id, long version, Instant startedAt, List<EvalSuiteResultDTO> results,
		RecordAuditDTO audit) {

}
