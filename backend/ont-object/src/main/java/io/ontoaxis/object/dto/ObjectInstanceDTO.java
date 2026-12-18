package io.ontoaxis.object.dto;

import java.util.Map;
import io.ontoaxis.core.dto.RecordAuditDTO;

/**
 * 最近成功提交的对象实例。
 *
 * @param id 资源的内部标识
 * @param businessKey 类型内唯一业务主键
 * @param title 可见标题或业务主键
 * @param properties 非空的可见属性值
 * @param version 对象版本
 * @param runId 实例最近变更的同步运行标识
 * @param release 固定的对象类型版本
 * @param deletionCandidate 来源中缺失且等待确认
 * @param audit 创建与更新审计信息
 * @author 乌草坡
 * @since 0.1.0
 */
public record ObjectInstanceDTO(String id, String businessKey, String title, Map<String, String> properties,
		long version, String runId, long release, boolean deletionCandidate, RecordAuditDTO audit) {
}
