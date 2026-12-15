package io.ontoaxis.basic.vo;

import java.util.List;

import io.ontoaxis.basic.dto.DictionaryDTO;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 字典管理定义。
 *
 * @param id 字典标识
 * @param code 稳定字典编码
 * @param name 字典名称
 * @param enabled 是否启用
 * @param sortOrder 显示顺序
 * @param items 本版本的字典项
 * @param publishedVersion 最近发布的版本号，未发布时为零
 * @param version 当前字典版本
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "字典管理定义")
public record DictionaryVO(@Schema(description = "字典标识", requiredMode = Schema.RequiredMode.REQUIRED) String id,
		@Schema(description = "稳定字典编码", requiredMode = Schema.RequiredMode.REQUIRED) String code,
		@Schema(description = "字典名称", requiredMode = Schema.RequiredMode.REQUIRED) String name,
		@Schema(description = "是否启用", requiredMode = Schema.RequiredMode.REQUIRED) boolean enabled,
		@Schema(description = "显示顺序", requiredMode = Schema.RequiredMode.REQUIRED) int sortOrder,
		@Schema(description = "本版本的字典项", requiredMode = Schema.RequiredMode.REQUIRED) List<DictionaryItemVO> items,
		@Schema(description = "最近发布的版本号，未发布时为零", requiredMode = Schema.RequiredMode.REQUIRED) int publishedVersion,
		@Schema(description = "当前字典版本", requiredMode = Schema.RequiredMode.REQUIRED) int version) {
	/**
	 * @param source 业务快照
	 * @return 管理页面所需的字段
	 */
	public static DictionaryVO fromDTO(DictionaryDTO source) {
		return new DictionaryVO(source.id(), source.code(), source.name(), source.enabled(), source.sortOrder(),
				source.items().stream().map(DictionaryItemVO::fromDTO).toList(), source.publishedVersion(),
				source.version());
	}
}
