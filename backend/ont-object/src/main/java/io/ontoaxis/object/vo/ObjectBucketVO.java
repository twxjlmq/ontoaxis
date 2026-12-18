package io.ontoaxis.object.vo;

import java.util.List;
import io.ontoaxis.object.dto.ObjectBucketDTO;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 分组统计视图。
 *
 * @param keys 按维度顺序排列的标签
 * @param value 统计值
 * @param count 实例数量
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "分组统计结果")
public record ObjectBucketVO(
		@Schema(description = "行和可选列标签", requiredMode = Schema.RequiredMode.REQUIRED) List<String> keys,
		@Schema(description = "精确数值文本，无数据时为空串", requiredMode = Schema.RequiredMode.REQUIRED) String value,
		@Schema(description = "分组对象总数", requiredMode = Schema.RequiredMode.REQUIRED) long count) {
	/**
	 * @return 可见分组与计算结果
	 */
	public static ObjectBucketVO from(ObjectBucketDTO item) {
		return new ObjectBucketVO(item.keys(), item.value(), item.count());
	}
}
