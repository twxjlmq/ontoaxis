package io.ontoaxis.object.dto;

import io.ontoaxis.core.dto.RecordAuditDTO;

/**
 * 动作执行记录。
 *
 * @param id 请求标识
 * @param actionId 动作类型标识
 * @param name 发起时的动作名称
 * @param version 发起时的动作版本
 * @param status 执行状态
 * @param message 执行结论或失败原因
 * @param result 仅成功时返回变更结果
 * @param audit 创建和更新记录
 * @author 乌草坡
 * @since 0.1.0
 */
public record ActionRunDTO(String id, String actionId, String name, long version, String status, String message,
		ActionResultDTO result, RecordAuditDTO audit) {
}
