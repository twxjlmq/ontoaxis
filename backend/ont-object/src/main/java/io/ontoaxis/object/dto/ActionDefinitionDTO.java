package io.ontoaxis.object.dto;

import java.util.List;
import java.util.Map;

/**
 * 动作规则、参数及提交条件。
 *
 * @param code 动作 API 名称
 * @param name 动作名称
 * @param description 说明，可为空串
 * @param status 动作状态
 * @param typeId 作用对象类型
 * @param effect 动作效果
 * @param linkTypeId 关联类型，非关联动作为空串
 * @param parameters 按表单顺序排列的属性编码
 * @param required 必须填写的参数编码
 * @param defaults 参数默认值
 * @param conditionField 条件属性，无条件时为空串
 * @param conditionValue 提交时要求的属性值
 * @param reviewer 同一身份域内的审批人主体，空串表示直接执行
 * @author 乌草坡
 * @since 0.1.0
 */
public record ActionDefinitionDTO(String code, String name, String description, String status, String typeId,
		String effect, String linkTypeId, List<String> parameters, List<String> required, Map<String, String> defaults,
		String conditionField, String conditionValue, String reviewer) {
}
