package io.ontoaxis.dataconnection.dto;

/**
 * 批量操作中单个文件及用户看到的版本。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public record SourceFileVersionDTO(String id, long version) {
}
