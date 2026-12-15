package io.ontoaxis.access.vo;

import java.util.List;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 机器应用角色候选。
 *
 * @param id 角色标识
 * @param name 角色名称
 * @param scopes 允许范围
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "机器应用角色候选")
public record MachineRoleVO(@Schema(description = "角色标识", requiredMode = Schema.RequiredMode.REQUIRED) String id,
		@Schema(description = "角色名称", requiredMode = Schema.RequiredMode.REQUIRED) String name,
		@Schema(description = "允许范围", requiredMode = Schema.RequiredMode.REQUIRED) List<CredentialScopeVO> scopes) {

}
