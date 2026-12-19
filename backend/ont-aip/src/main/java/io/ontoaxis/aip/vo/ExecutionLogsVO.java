package io.ontoaxis.aip.vo;

import java.util.List;
import io.ontoaxis.aip.dto.ExecutionLogsDTO;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 按事件分页的服务日志及筛选范围内的错误和用量
 *
 * @param total 事件总数
 * @param items 当前页
 * @param errors 最多五十类错误
 * @param models 最多五十个模型
 * @author 乌草坡
 * @since 0.1.0
 */
public record ExecutionLogsVO(@Schema(description = "事件总数", requiredMode = Schema.RequiredMode.REQUIRED) long total,
		@Schema(description = "当前页", requiredMode = Schema.RequiredMode.REQUIRED) List<ExecutionLogVO> items,
		@Schema(description = "最多五十类错误", requiredMode = Schema.RequiredMode.REQUIRED) List<ExecutionErrorVO> errors,
		@Schema(description = "最多五十个模型", requiredMode = Schema.RequiredMode.REQUIRED) List<ExecutionModelVO> models) {
	/**
	 * @param row 可见的运行数据
	 * @return 前端展示信息
	 */
	public static ExecutionLogsVO from(ExecutionLogsDTO row) {
		return new ExecutionLogsVO(row.total(), row.items().stream().map(ExecutionLogVO::from).toList(),
				row.errors().stream().map(ExecutionErrorVO::from).toList(),
				row.models().stream().map(ExecutionModelVO::from).toList());
	}
}
