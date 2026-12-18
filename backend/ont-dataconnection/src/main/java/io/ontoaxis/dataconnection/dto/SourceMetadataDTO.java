package io.ontoaxis.dataconnection.dto;

/** 库、表或字段元数据，不含行数据。 */
public record SourceMetadataDTO(String name, String type) {
}
