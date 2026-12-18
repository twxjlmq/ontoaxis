package io.ontoaxis.logic.dto;

import io.ontoaxis.core.dto.RecordAuditDTO;

/**
 * 函数运行摘要。
 *
 * @param id 运行标识
 * @param functionId 函数标识
 * @param version 草稿基线版本
 * @param release 发布版本，试算和测试为零
 * @param mode 执行方式
 * @param caller 可信调用入口
 * @param status 执行状态
 * @param message 结果摘要
 * @param elapsedUs 执行耗时（微秒）
 * @param audit 执行人和时间
 * @author 乌草坡
 * @since 0.1.0
 */
public record LogicRunDTO(String id, String functionId, long version, long release, String mode, String caller,
		String status, String message, long elapsedUs, RecordAuditDTO audit) {

}
