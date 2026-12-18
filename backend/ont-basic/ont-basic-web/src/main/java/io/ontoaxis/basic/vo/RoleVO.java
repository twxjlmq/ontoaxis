package io.ontoaxis.basic.vo;

import io.ontoaxis.basic.dto.RoleDTO;
import io.ontoaxis.core.dto.RecordAuditDTO;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 提供角色管理展示及并发版本。
 *
 * @param id UUID格式的角色独立字符串标识
 * @param code 创建后保持稳定的角色编码
 * @param name 角色显示名称
 * @param enabled 角色是否启用
 * @param builtin 是否为受保护的内置角色
 * @param version 角色及其授权聚合的并发版本
 * @param audit 创建和修改记录，缺失时为空
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "提供角色管理展示及并发版本。")
public record RoleVO(@Schema(description = "UUID格式的角色独立字符串标识", requiredMode = Schema.RequiredMode.REQUIRED) String id,
		@Schema(description = "创建后保持稳定的角色编码", requiredMode = Schema.RequiredMode.REQUIRED) String code,
		@Schema(description = "角色显示名称", requiredMode = Schema.RequiredMode.REQUIRED) String name,
		@Schema(description = "角色是否启用", requiredMode = Schema.RequiredMode.REQUIRED) boolean enabled,
		@Schema(description = "是否为受保护的内置角色", requiredMode = Schema.RequiredMode.REQUIRED) boolean builtin,
		@Schema(description = "角色及其授权聚合的并发版本", requiredMode = Schema.RequiredMode.REQUIRED) long version,
		@Schema(description = "创建和修改记录", nullable = true) RecordAuditDTO audit) {

	/**
	 * 从持久化模型提取接口展示字段。
	 * @param model 已读取的业务数据
	 * @return 不暴露持久化类型的接口视图
	 */
	public static RoleVO fromDTO(RoleDTO model) {
		return new RoleVO(model.id(), model.code(), model.name(), model.enabled(), model.builtin(), model.version(),
				model.audit());
	}
}
