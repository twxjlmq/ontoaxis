package io.ontoaxis.object.dto;

import java.util.Map;

import io.ontoaxis.core.dto.ExecutionParentDTO;

/**
 * 已提交的对象版本事件，保留前一个版本用于条件跃迁判断。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public record ObjectChangeDTO(long position, String id, long version, String kind, Map<String, String> fields,
		Map<String, String> previous, String actionRequestId, ExecutionParentDTO source) {
}
