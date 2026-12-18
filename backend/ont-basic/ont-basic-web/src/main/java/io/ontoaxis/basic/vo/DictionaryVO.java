package io.ontoaxis.basic.vo;

import io.ontoaxis.basic.dto.DictionaryDTO;
import io.ontoaxis.core.dto.RecordAuditDTO;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 字典管理定义。
 *
 * @param id 字典标识
 * @param code 稳定字典编码
 * @param name 字典名称
 * @param enabled 是否启用
 * @param sortOrder 显示顺序
 * @param parentId 上级节点，根字典为空
 * @param remark 备注
 * @param hasChildren 管理列表中是否有下级，其他场景为空
 * @param audit 创建和修改记录，缺失时为空
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "字典管理定义")
public record DictionaryVO(@Schema(description = "字典标识", requiredMode = Schema.RequiredMode.REQUIRED) String id,
		@Schema(description = "稳定字典编码", requiredMode = Schema.RequiredMode.REQUIRED) String code,
		@Schema(description = "字典名称", requiredMode = Schema.RequiredMode.REQUIRED) String name,
		@Schema(description = "是否启用", requiredMode = Schema.RequiredMode.REQUIRED) boolean enabled,
		@Schema(description = "显示顺序", requiredMode = Schema.RequiredMode.REQUIRED) int sortOrder,
		@Schema(description = "上级标识，根节点为空", nullable = true) String parentId,
		@Schema(description = "备注", nullable = true) String remark,
		@Schema(description = "管理列表是否有下级", nullable = true) Boolean hasChildren,
		@Schema(description = "创建和修改记录", nullable = true) RecordAuditDTO audit) {
	/**
	 * @param source 业务快照
	 * @return 管理页面所需的字段
	 */
	public static DictionaryVO fromDTO(DictionaryDTO source) {
		return new DictionaryVO(source.id(), source.code(), source.name(), source.enabled(), source.sortOrder(),
				source.parentId(), source.remark(), source.hasChildren(), source.audit());
	}
}
