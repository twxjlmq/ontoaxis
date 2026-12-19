package io.ontoaxis.aip.dto;

/**
 * 资源模块核准的执行历史查询范围。
 *
 * @param kind 类型
 * @param id 编号
 * @param name 当前名称
 * @author 乌草坡
 * @since 0.1.0
 */
public record ExecutionResourceDTO(String kind, String id, String name) {
}
