package io.ontoaxis.dataset.vo;

import io.ontoaxis.dataset.dto.DatasetFieldDTO;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 输出字段业务口径。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "输出字段业务口径")
public record DatasetFieldVO(@Schema(description = "字段名", requiredMode = Schema.RequiredMode.REQUIRED) String name,
		@Schema(description = "业务定义", requiredMode = Schema.RequiredMode.REQUIRED) String meaning,
		@Schema(description = "单位", requiredMode = Schema.RequiredMode.REQUIRED) String unit,
		@Schema(description = "时间口径", requiredMode = Schema.RequiredMode.REQUIRED) String timeBasis,
		@Schema(description = "必填", requiredMode = Schema.RequiredMode.REQUIRED) boolean required,
		@Schema(description = "唯一", requiredMode = Schema.RequiredMode.REQUIRED) boolean unique) {
	/** 将受控输入转换为服务参数。 */
	public DatasetFieldDTO toDTO() {
		return new DatasetFieldDTO(name, meaning, unit, timeBasis, required, unique);
	}

	/** 从定义快照还原业务口径。 */
	public static DatasetFieldVO from(DatasetFieldDTO f) {
		return new DatasetFieldVO(f.name(), f.meaning(), f.unit(), f.timeBasis(), f.required(), f.unique());
	}
}
