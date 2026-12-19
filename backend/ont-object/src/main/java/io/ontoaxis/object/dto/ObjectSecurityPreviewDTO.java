package io.ontoaxis.object.dto;

import java.util.List;

/**
 * 权限预览结果。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public record ObjectSecurityPreviewDTO(boolean allowed, List<String> rules, String reason, List<String> plain,
		List<String> masked, List<String> searchable, List<String> operations, List<String> editable) {
}
