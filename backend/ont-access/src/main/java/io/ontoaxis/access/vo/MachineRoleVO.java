package io.ontoaxis.access.vo;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import io.ontoaxis.core.dto.MachineRoleDTO;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 接入应用角色候选。
 *
 * @param id 角色标识
 * @param name 角色名称
 * @param scopes 允许范围
 * @param disabledReason 不可选择的原因，可选时为空
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "接入应用角色候选")
public record MachineRoleVO(@Schema(description = "角色标识", requiredMode = Schema.RequiredMode.REQUIRED) String id,
		@Schema(description = "角色名称", requiredMode = Schema.RequiredMode.REQUIRED) String name,
		@Schema(description = "允许范围", requiredMode = Schema.RequiredMode.REQUIRED) List<CredentialScopeVO> scopes,
		@Schema(description = "不可选择的原因", nullable = true) String disabledReason) {

	/**
	 * 只向前端返回当前管理员可以授予的范围。
	 * @param role 启用的普通角色及外部权限
	 * @param grantable 当前管理员可授予的编码
	 * @return 角色候选及不可选择原因
	 */
	public static MachineRoleVO fromDTO(MachineRoleDTO role, Set<String> grantable) {
		var allowed = new HashSet<>(role.permissions());
		allowed.retainAll(grantable);
		String reason = null;
		if (role.permissions().isEmpty())
			reason = "未配置外部接口读取权限";
		else if (allowed.isEmpty())
			reason = "当前账号无权授予该角色的访问范围";
		return new MachineRoleVO(role.id(), role.name(), CredentialScopeVO.options(allowed), reason);
	}

}
