package io.ontoaxis.dataconnection.dto;

/**
 * 接口写入参数。
 *
 * @param name 接口名称
 * @param method GET 或 POST
 * @param path 来源地址下的相对路径，空串表示来源本身
 * @param rules 请求参数和提取规则
 * @param enabled 是否启用
 * @param sourceVersion 预期数据源版本
 * @param version 修改时必填的接口配置版本，新建时省略
 * @author 乌草坡
 * @since 0.1.0
 */
public record SaveApiEndpointDTO(String name, String method, String path, ApiEndpointRulesDTO rules, boolean enabled,
		long sourceVersion, Long version) {

}
