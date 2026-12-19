package io.ontoaxis.aip.dto;

import java.util.List;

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
public record ExecutionLogsDTO(long total, List<ExecutionLogDTO> items, List<ExecutionErrorDTO> errors,
		List<ExecutionModelDTO> models) {
}
