package io.ontoaxis.basic.dto;

import java.util.List;

import io.ontoaxis.core.dto.RecordAuditDTO;
import io.ontoaxis.core.security.identity.DirectoryDepartment;
import io.ontoaxis.core.security.identity.DirectoryUser;
import io.ontoaxis.core.security.policy.DataScopeMode;

/**
 * 角色数据范围管理视图，展示稳定目标、名称快照及独立并发版本。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public record RoleDataScopeDetailsDTO(String roleId, DataScopeMode mode, List<String> userIds,
		List<String> departmentIds, List<DirectoryUser> users, List<DirectoryDepartment> departments, long version,
		boolean editable, RecordAuditDTO audit) {
}
