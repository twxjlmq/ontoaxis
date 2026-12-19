package io.ontoaxis.aip.dto;

import java.util.List;

/**
 * 按开始时间分页的调用链
 *
 * @param total 匹配链路数
 * @param items 当前页
 * @author 乌草坡
 * @since 0.1.0
 */
public record ExecutionPageDTO(long total, List<ExecutionChainDTO> items) {
}
