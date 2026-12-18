package io.ontoaxis.dataconnection.dto;

/**
 * 限定当前配置可见的内容版本。
 *
 * @param sourceId 本人来源标识
 * @param sourceVersion 来源内容绑定版本，独立于元数据的编辑版本
 * @param endpointId 接口标识，在线文档为空
 * @param generation 接口规则代次，在线文档为零
 * @author 乌草坡
 * @since 0.1.0
 */
public record SourceVersionScopeDTO(String sourceId, long sourceVersion, String endpointId, long generation) {

}
