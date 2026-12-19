package io.ontoaxis.object.vo;

import java.util.List;
import io.ontoaxis.object.dto.ObjectExplorerSchemaDTO;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 对象浏览器属性及可用查询条件。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "当前访问者可浏览的对象类型")
public record ObjectExplorerSchemaVO(
		@Schema(description = "目录摘要", requiredMode = Schema.RequiredMode.REQUIRED) ObjectTypeSummaryVO summary,
		@Schema(description = "生效的可见属性", requiredMode = Schema.RequiredMode.REQUIRED) ObjectTypeDefinitionVO definition,
		@Schema(description = "允许检索与统计的属性编码", requiredMode = Schema.RequiredMode.REQUIRED) List<String> searchable,
		@Schema(description = "可能脱敏或逐行隐藏的属性编码", requiredMode = Schema.RequiredMode.REQUIRED) List<String> masked,
		@Schema(description = "是否启用实例保护", requiredMode = Schema.RequiredMode.REQUIRED) boolean protectedType,
		@Schema(description = "安全规则允许的候选操作，具体对象提交时校验",
				requiredMode = Schema.RequiredMode.REQUIRED) List<String> operations,
		@Schema(description = "安全规则允许编辑的候选属性", requiredMode = Schema.RequiredMode.REQUIRED) List<String> editable) {
	/**
	 * @param schema 已按当前授权过滤的定义
	 * @return 浏览器视图
	 */
	public static ObjectExplorerSchemaVO from(ObjectExplorerSchemaDTO schema) {
		return new ObjectExplorerSchemaVO(ObjectTypeSummaryVO.from(schema.summary()),
				ObjectTypeDefinitionVO.from(schema.definition()), schema.searchable(), schema.masked(),
				schema.protectedType(), schema.operations(), schema.editable());
	}
}
