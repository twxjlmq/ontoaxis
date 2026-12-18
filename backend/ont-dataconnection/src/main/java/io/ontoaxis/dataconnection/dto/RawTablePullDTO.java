package io.ontoaxis.dataconnection.dto;

/**
 * 拉取指定来源的结构，重新同步时同时携带原登记标识及版本。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public record RawTablePullDTO(String schemaName, String tableName, long sourceVersion, String id, Long version) {
}
