package io.ontoaxis.basic.vo;

import io.ontoaxis.basic.dto.DictionaryItemDTO;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 字典项明细。
 *
 * @param id 已有字典项标识，新增不传
 * @param code 稳定选项编码
 * @param name 选项名称
 * @param enabled 是否启用
 * @param sortOrder 显示顺序
 * @param parentCode 上级选项编码，空值表示一级选项
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "字典项明细")
public record DictionaryItemVO(
		@Schema(description = "已有字典项标识，新增不传", requiredMode = Schema.RequiredMode.REQUIRED) String id,
		@Schema(description = "稳定选项编码", requiredMode = Schema.RequiredMode.REQUIRED) String code,
		@Schema(description = "选项名称", requiredMode = Schema.RequiredMode.REQUIRED) String name,
		@Schema(description = "是否启用", requiredMode = Schema.RequiredMode.REQUIRED) boolean enabled,
		@Schema(description = "显示顺序", requiredMode = Schema.RequiredMode.REQUIRED) int sortOrder,
		@Schema(description = "上级选项编码，一级选项为空", requiredMode = Schema.RequiredMode.NOT_REQUIRED,
				nullable = true) String parentCode) {
	/**
	 * @param source 业务快照
	 * @return 管理页面所需的字段
	 */
	public static DictionaryItemVO fromDTO(DictionaryItemDTO source) {
		return new DictionaryItemVO(source.id(), source.code(), source.name(), source.enabled(), source.sortOrder(),
				source.parentCode());
	}
}
