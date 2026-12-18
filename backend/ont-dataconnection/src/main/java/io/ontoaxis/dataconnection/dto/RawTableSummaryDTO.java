package io.ontoaxis.dataconnection.dto;

/**
 * 仅查询表摘要和来源标识，避免在管理列表中读取字段正文和连接凭据。
 *
 * @param table 本地登记摘要
 * @param sourceId 数据源标识
 * @param sourceName 数据源名称
 * @param sourceEnabled 数据源是否已启用
 * @param sourceVersion 同步时校验的数据源版本
 * @param catalog 内部目录名，用于解析旧版来源
 * @param connector 数据库连接器，旧版记录查库时可能为空
 * @author 乌草坡
 * @since 0.1.0
 */
public record RawTableSummaryDTO(RawTableDTO table, String sourceId, String sourceName, boolean sourceEnabled,
		long sourceVersion, String catalog, String connector) {
}
