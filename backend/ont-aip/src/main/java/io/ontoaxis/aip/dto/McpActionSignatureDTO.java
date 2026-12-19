package io.ontoaxis.aip.dto;

import java.util.List;

/**
 * 动作预检参数，不返回审核人、条件值或默认参数。
 *
 * @param actionId 动作标识
 * @param version 发布版本
 * @param name 名称
 * @param typeId 对象类型
 * @param effect 动作效果
 * @param linkTypeId 关联类型，非关联动作为空串
 * @param parameters 支持的参数
 * @param required 必填参数
 * @param requiresReview 是否需要审核
 * @author 乌草坡
 * @since 0.1.0
 */
public record McpActionSignatureDTO(String actionId, long version, String name, String typeId, String effect,
		String linkTypeId, List<String> parameters, List<String> required, boolean requiresReview) {
}
