package io.ontoaxis.object.vo;

import java.util.List;

import io.ontoaxis.object.dto.ObjectTypeDetailDTO;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 对象类型详情与版本记录。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "对象类型详情与版本记录")
public record ObjectTypeDetailVO(
		@Schema(description = "目录摘要", requiredMode = Schema.RequiredMode.REQUIRED) ObjectTypeSummaryVO summary,
		@Schema(description = "当前查看的版本，零表示当前版本", requiredMode = Schema.RequiredMode.REQUIRED) long release,
		@Schema(description = "类型定义", requiredMode = Schema.RequiredMode.REQUIRED) ObjectTypeDefinitionVO definition,
		@Schema(description = "最近保存记录", requiredMode = Schema.RequiredMode.REQUIRED) List<ObjectTypeVersionVO> versions,
		@Schema(description = "当前引用该类型的资源说明", requiredMode = Schema.RequiredMode.REQUIRED) List<String> references) {

	/** 将业务定义转换为对外视图。 */
	public static ObjectTypeDetailVO from(ObjectTypeDetailDTO value) {
		return new ObjectTypeDetailVO(ObjectTypeSummaryVO.from(value.summary()), value.release(),
				ObjectTypeDefinitionVO.from(value.definition()),
				value.versions().stream().map(ObjectTypeVersionVO::from).toList(), value.references());
	}

}
