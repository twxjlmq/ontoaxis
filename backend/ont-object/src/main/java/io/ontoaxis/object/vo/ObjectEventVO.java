package io.ontoaxis.object.vo;

import java.time.Instant;
import io.ontoaxis.object.dto.ObjectEventDTO;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 实例变更历史。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "实例变更历史")
public record ObjectEventVO(@Schema(description = "变更类型", requiredMode = Schema.RequiredMode.REQUIRED) String kind,
		@Schema(description = "实例版本", requiredMode = Schema.RequiredMode.REQUIRED) long version,
		@Schema(description = "同步运行", requiredMode = Schema.RequiredMode.REQUIRED) String runId,
		@Schema(description = "发生时间", requiredMode = Schema.RequiredMode.REQUIRED) Instant createdAt,
		@Schema(description = "执行人", requiredMode = Schema.RequiredMode.REQUIRED) String creator) {

	/**
	 * 转换为对外视图。
	 * @param value 服务返回的业务数据
	 * @return 对外展示的视图
	 */
	public static ObjectEventVO from(ObjectEventDTO value) {
		return new ObjectEventVO(value.kind(), value.version(), value.runId(), value.createdAt(), value.creator());
	}

}
