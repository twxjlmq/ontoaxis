package io.ontoaxis.object.vo;

import io.ontoaxis.object.dto.ActionResultDTO;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.Map;

/**
 * 动作变更预览或提交结果。
 *
 * @param objectId 操作的对象标识
 * @param objectVersion 对象版本
 * @param linkId 受影响关联标识
 * @param before 变更前属性
 * @param after 变更后属性
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "动作变更预览或提交结果")
public record ActionResultVO(
		@Schema(description = "操作的对象标识", requiredMode = Schema.RequiredMode.REQUIRED) String objectId,
		@Schema(description = "对象版本", requiredMode = Schema.RequiredMode.REQUIRED) long objectVersion,
		@Schema(description = "受影响关联标识", requiredMode = Schema.RequiredMode.REQUIRED) String linkId,
		@Schema(description = "变更前属性", requiredMode = Schema.RequiredMode.REQUIRED) Map<String, String> before,
		@Schema(description = "变更后属性", requiredMode = Schema.RequiredMode.REQUIRED) Map<String, String> after) {

	/**
	 * @param value 动作服务返回的结果
	 * @return 接口视图
	 */
	public static ActionResultVO from(ActionResultDTO value) {
		return new ActionResultVO(value.objectId(), value.objectVersion(), value.linkId(), value.before(),
				value.after());
	}
}
