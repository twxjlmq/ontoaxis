package io.ontoaxis.aip.vo;

import java.time.Instant;
import java.util.List;

import io.ontoaxis.aip.dto.EvalSuiteResultDTO;
import io.ontoaxis.aip.dto.EvalSuiteRunDTO;
import io.ontoaxis.core.dto.RecordAuditDTO;
import io.swagger.v3.oas.annotations.media.Schema;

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
public record EvalSuiteExecutionVO(@Schema(description = "运行标识", requiredMode = Schema.RequiredMode.REQUIRED) String id,
		@Schema(description = "套件修订号", requiredMode = Schema.RequiredMode.REQUIRED) long version,
		@Schema(description = "开始时间", requiredMode = Schema.RequiredMode.REQUIRED) Instant startedAt,
		@Schema(description = "按目标、用例和迭代排列的结果",
				requiredMode = Schema.RequiredMode.REQUIRED) List<EvalSuiteResultDTO> results,
		@Schema(description = "创建记录", requiredMode = Schema.RequiredMode.REQUIRED) RecordAuditDTO audit) {

	/**
	 * @param run 可见运行记录
	 * @return 运行结果与创建信息
	 */
	public static EvalSuiteExecutionVO from(EvalSuiteRunDTO run) {
		return new EvalSuiteExecutionVO(run.id(), run.version(), run.startedAt(), run.results(), run.audit());
	}
}
