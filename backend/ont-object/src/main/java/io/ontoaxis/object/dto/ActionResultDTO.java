package io.ontoaxis.object.dto;

import java.util.Map;

/**
 * 动作变更预览或提交结果。
 *
 * @param objectId 操作的对象标识
 * @param objectVersion 对象版本
 * @param linkId 受影响关联标识
 * @param before 变更前属性
 * @param after 变更后属性
 * @author 乌草坡
 * @since 0.1.0
 */
public record ActionResultDTO(String objectId, long objectVersion, String linkId, Map<String, String> before,
		Map<String, String> after) {
}
