package io.ontoaxis.basic.vo;

import java.util.List;

import io.ontoaxis.core.dto.RecordAuditDTO;
import io.ontoaxis.core.security.identity.DirectoryDepartment;
import io.ontoaxis.core.security.identity.DirectoryUser;
import io.ontoaxis.core.security.policy.DataScopeMode;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 角色数据范围管理视图，展示稳定目标、名称快照及独立并发版本。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "角色数据范围管理视图，展示稳定目标、名称快照及独立并发版本。")
public record RoleDataScopeVO(
		@Schema(description = "配置所属角色的稳定ID", requiredMode = Schema.RequiredMode.REQUIRED) String roleId,
		@Schema(description = "数据可见范围模式", requiredMode = Schema.RequiredMode.REQUIRED) DataScopeMode mode,
		@Schema(description = "自定义范围内选择的用户稳定ID", requiredMode = Schema.RequiredMode.REQUIRED) List<String> userIds,
		@Schema(description = "自定义范围内选择的部门稳定ID",
				requiredMode = Schema.RequiredMode.REQUIRED) List<String> departmentIds,
		@Schema(description = "所选用户的只读展示信息", requiredMode = Schema.RequiredMode.REQUIRED) List<DirectoryUser> users,
		@Schema(description = "所选部门的只读展示信息",
				requiredMode = Schema.RequiredMode.REQUIRED) List<DirectoryDepartment> departments,
		@Schema(description = "数据范围配置的预期版本", requiredMode = Schema.RequiredMode.REQUIRED) long version,
		@Schema(description = "当前配置是否允许编辑", requiredMode = Schema.RequiredMode.REQUIRED) boolean editable,
		@Schema(description = "范围创建与修改信息，未配置时为空", nullable = true) RecordAuditDTO audit) {
}
