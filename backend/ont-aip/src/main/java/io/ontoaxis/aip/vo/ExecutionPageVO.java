package io.ontoaxis.aip.vo;

import java.util.List;
import io.ontoaxis.aip.dto.ExecutionPageDTO;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 按开始时间分页的调用链
 *
 * @param total 匹配链路数
 * @param items 当前页
 * @author 乌草坡
 * @since 0.1.0
 */
public record ExecutionPageVO(@Schema(description = "匹配链路数", requiredMode = Schema.RequiredMode.REQUIRED) long total,
		@Schema(description = "当前页", requiredMode = Schema.RequiredMode.REQUIRED) List<ExecutionChainVO> items) {
	/**
	 * @param row 可见的运行数据
	 * @return 前端展示信息
	 */
	public static ExecutionPageVO from(ExecutionPageDTO row) {
		return new ExecutionPageVO(row.total(), row.items().stream().map(ExecutionChainVO::from).toList());
	}
}
