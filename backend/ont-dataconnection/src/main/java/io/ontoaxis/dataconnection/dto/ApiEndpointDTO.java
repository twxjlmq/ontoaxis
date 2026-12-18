package io.ontoaxis.dataconnection.dto;

import java.time.Instant;

import io.ontoaxis.core.dto.RecordAuditDTO;

/**
 * 接口配置及同步状态。
 *
 * @param id 接口标识
 * @param name 接口名称
 * @param method GET 或 POST
 * @param path 来源地址下的相对路径，空串表示来源本身
 * @param rules 请求参数和提取规则
 * @param enabled 是否启用
 * @param version 接口配置版本
 * @param updatedAt 最后一次配置修改时间
 * @param updater 修改人
 * @param syncedAt 最近成功同步时间，未同步为空
 * @param recordCount 最近同步记录数
 * @param audit 创建及最近修改信息
 * @author 乌草坡
 * @since 0.1.0
 */
public record ApiEndpointDTO(String id, String name, String method, String path, ApiEndpointRulesDTO rules,
		boolean enabled, long version, Instant updatedAt, String updater, Instant syncedAt, int recordCount,
		RecordAuditDTO audit) {
}
