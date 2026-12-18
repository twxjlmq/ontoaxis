package io.ontoaxis.object.vo;

import java.util.Map;
import io.ontoaxis.core.dto.RecordAuditDTO;
import io.ontoaxis.object.dto.ObjectInstanceDTO;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 最近成功提交的对象实例。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "最近成功提交的对象实例")
public record ObjectInstanceVO(@Schema(description = "内部对象标识", requiredMode = Schema.RequiredMode.REQUIRED) String id,
		@Schema(description = "业务主键", requiredMode = Schema.RequiredMode.REQUIRED) String businessKey,
		@Schema(description = "对象标题", requiredMode = Schema.RequiredMode.REQUIRED) String title,
		@Schema(description = "按属性 API 名称索引的非空值",
				requiredMode = Schema.RequiredMode.REQUIRED) Map<String, String> properties,
		@Schema(description = "对象版本", requiredMode = Schema.RequiredMode.REQUIRED) long version,
		@Schema(description = "最近变更的同步运行", requiredMode = Schema.RequiredMode.REQUIRED) String runId,
		@Schema(description = "对应的对象类型版本", requiredMode = Schema.RequiredMode.REQUIRED) long release,
		@Schema(description = "是否待删除", requiredMode = Schema.RequiredMode.REQUIRED) boolean deletionCandidate,
		@Schema(description = "审计信息", requiredMode = Schema.RequiredMode.REQUIRED) RecordAuditDTO audit) {

	/**
	 * 转换为对外视图。
	 * @param value 服务返回的业务数据
	 * @return 对外展示的视图
	 */
	public static ObjectInstanceVO from(ObjectInstanceDTO value) {
		return new ObjectInstanceVO(value.id(), value.businessKey(), value.title(), value.properties(), value.version(),
				value.runId(), value.release(), value.deletionCandidate(), value.audit());
	}

}
