package io.ontoaxis.automation.dto;

import io.ontoaxis.core.dto.ExecutionParentDTO;
import io.ontoaxis.web.task.TaskLease;

/**
 * 领取后固定的执行凭据、触发位置、规则与最近一步进度。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public record AutomationWorkDTO(TaskLease lease, AutomationDefinitionDTO definition, AutomationRunDTO run,
		long position, int failures, String actionRequestId, ExecutionParentDTO source) {
}
