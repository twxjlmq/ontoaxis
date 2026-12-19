package io.ontoaxis.aip.dto;

/**
 * 实验中的注册模型。
 *
 * @param providerId 注册标识
 * @param providerVersion 提供商配置版本
 * @param model 模型名称
 * @author 乌草坡
 * @since 0.1.0
 */
public record EvalModelDTO(String providerId, long providerVersion, String model) {
}
