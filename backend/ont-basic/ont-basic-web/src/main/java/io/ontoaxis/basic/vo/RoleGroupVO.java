package io.ontoaxis.basic.vo;

import io.ontoaxis.core.dto.RecordAuditDTO;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 角色群组绑定。
 *
 * @param id 绑定标识
 * @param path 群组路径
 * @param audit 创建和修改记录，缺失时为空
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "角色群组绑定")
public record RoleGroupVO(@Schema(description = "绑定标识", requiredMode = Schema.RequiredMode.REQUIRED) String id,
		@Schema(description = "群组路径", requiredMode = Schema.RequiredMode.REQUIRED) String path,
		@Schema(description = "创建和修改记录", nullable = true) RecordAuditDTO audit) {

}
