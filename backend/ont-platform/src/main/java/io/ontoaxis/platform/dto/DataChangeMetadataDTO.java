package io.ontoaxis.platform.dto;

import java.util.Map;

import io.ontoaxis.platform.security.identity.AuthenticatedIdentity;

/**
 * 承载变更来源、操作及可信操作者等事实，不指定消费者或存储方式。
 *
 * @param resourceType 来源模块声明的资源类型
 * @param resourceId 稳定资源标识
 * @param operation 业务操作编码
 * @param actor 可信操作者，由入口作为普通业务元数据传入
 * @param targetIdentity 涉及成员时的目标身份，可为空
 * @param resourceVersion 资源版本，可为空
 * @param details 白名单业务补充事实；值须不可变，不传凭据或完整请求
 * @author 乌草坡
 * @since 0.1.0
 */
public record DataChangeMetadataDTO(String resourceType, String resourceId, String operation,
		AuthenticatedIdentity actor, AuthenticatedIdentity targetIdentity, Long resourceVersion,
		Map<String, Object> details) {
	public DataChangeMetadataDTO {
		details = Map.copyOf(details);
	}
}
