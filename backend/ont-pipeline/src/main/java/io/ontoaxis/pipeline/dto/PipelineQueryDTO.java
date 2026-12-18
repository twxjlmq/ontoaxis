package io.ontoaxis.pipeline.dto;

/**
 * 数据集预览和导出的受控列操作，字段名仅能从编译后的输出中解析。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public record PipelineQueryDTO(String field, String value, boolean exclude, String sortField, String sortDirection,
		int limit) {
}
