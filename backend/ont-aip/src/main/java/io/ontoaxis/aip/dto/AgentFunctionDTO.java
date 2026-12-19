package io.ontoaxis.aip.dto;

import java.util.List;

/**
 * 助手函数签名，不含默认值、对象集合和系统指令。
 *
 * @param release 正式版本
 * @param enabled 是否允许函数调用
 * @param inputs 可覆盖的文本变量名称
 * @author 乌草坡
 * @since 0.1.0
 */
public record AgentFunctionDTO(long release, boolean enabled, List<String> inputs) {
}
