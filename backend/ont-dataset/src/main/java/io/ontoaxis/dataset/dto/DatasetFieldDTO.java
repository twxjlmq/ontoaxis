package io.ontoaxis.dataset.dto;

/**
 * 输出字段业务口径。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public record DatasetFieldDTO(String name, String meaning, String unit, String timeBasis, boolean required,
		boolean unique) {
}
