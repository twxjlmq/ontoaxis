package io.ontoaxis.aip.dto;

/**
 * 供预检或运行时定位资源的当前可用版本。
 *
 * @param id 函数或动作标识
 * @param code 编码
 * @param name 显示名称
 * @param version 发布序号
 * @author 乌草坡
 * @since 0.1.0
 */
public record McpCallableDTO(String id, String code, String name, long version) {
}
