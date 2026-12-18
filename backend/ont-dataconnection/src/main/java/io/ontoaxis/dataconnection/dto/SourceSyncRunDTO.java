package io.ontoaxis.dataconnection.dto;

/**
 * 单次定时读取的版本与执行身份引用，不携带凭据。
 *
 * @param id 已领取的计划标识
 * @param issuer 身份签发者
 * @param subject 来源负责人的身份标识
 * @param sourceId 来源标识
 * @param sourceVersion 来源配置版本
 * @param endpointId 接口标识，在线文档为空
 * @param endpointVersion 接口配置版本，在线文档为零
 * @param version 计划版本
 * @author 乌草坡
 * @since 0.1.0
 */
public record SourceSyncRunDTO(String id, String issuer, String subject, String sourceId, long sourceVersion,
		String endpointId, long endpointVersion, long version) {
}
