package io.ontoaxis.aip.dto;

/**
 * 查询调用链的筛选条件。
 *
 * @param kind 实际调用类型
 * @param keyword 请求、名称、错误或标识
 * @param status 执行状态
 * @param days 回溯天数
 * @param page 当前页
 * @param pageSize 页容量
 * @author 乌草坡
 * @since 0.1.0
 */
public record ExecutionFilterDTO(String kind, String keyword, String status, int days, int page, int pageSize) {
}
