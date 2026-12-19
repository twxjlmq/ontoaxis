package io.ontoaxis.object.vo;

import io.ontoaxis.object.dto.ObjectFieldImpactDTO;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 所选数据集发布版本影响的对象属性。
 *
 * @param field 来源数据集的字段名
 * @param typeCode 当前对象类型的 API 名称
 * @param release 对象类型的当前生效版本
 * @param property 映射到该字段的属性 API 名称
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "数据集字段下游对象属性")
public record ObjectFieldImpactVO(
		@Schema(description = "数据集字段名", requiredMode = Schema.RequiredMode.REQUIRED) String field,
		@Schema(description = "对象类型 API 名称", requiredMode = Schema.RequiredMode.REQUIRED) String typeCode,
		@Schema(description = "当前类型版本", requiredMode = Schema.RequiredMode.REQUIRED) long release,
		@Schema(description = "对象属性 API 名称", requiredMode = Schema.RequiredMode.REQUIRED) String property) {
	/**
	 * 转换一项可见的字段映射。
	 * @param item 已核验数据集修订和对象可见性的映射
	 * @return 定位字段和属性所需的元数据
	 */
	public static ObjectFieldImpactVO from(ObjectFieldImpactDTO item) {
		return new ObjectFieldImpactVO(item.field(), item.typeCode(), item.release(), item.property());
	}
}
