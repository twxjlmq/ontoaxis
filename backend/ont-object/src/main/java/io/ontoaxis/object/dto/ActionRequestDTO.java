package io.ontoaxis.object.dto;

import java.util.Map;

/**
 * 动作参数及预期版本。
 *
 * @param requestId 请求 UUID，重试时保持不变
 * @param version 动作版本
 * @param objectId 来源对象标识，不适用时为空串
 * @param objectVersion 对应预期版本，不适用时为零
 * @param targetId 目标对象标识，不适用时为空串
 * @param targetVersion 对应预期版本，不适用时为零
 * @param linkId 待解除关联标识，不适用时为空串
 * @param linkVersion 对应预期版本，不适用时为零
 * @param values 调用方填写的参数值
 * @author 乌草坡
 * @since 0.1.0
 */
public record ActionRequestDTO(String requestId, long version, String objectId, long objectVersion, String targetId,
		long targetVersion, String linkId, long linkVersion, Map<String, String> values) {
}
