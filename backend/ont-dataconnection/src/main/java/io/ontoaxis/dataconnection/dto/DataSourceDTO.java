package io.ontoaxis.dataconnection.dto;

import java.util.Map;

import io.ontoaxis.core.dto.RecordAuditDTO;
import io.ontoaxis.dataconnection.entity.RemoteAuthType;

/** 数据源记录摘要，不携带数据库认证信息。 */
public record DataSourceDTO(String id, String name, String catalog, String connector, String address, String documentId,
		RemoteAuthType authType, boolean dynamic, Map<String, String> parameters, String purpose, String owner,
		boolean enabled, long version, RecordAuditDTO audit) {
}
