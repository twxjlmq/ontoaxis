package io.ontoaxis.object.vo;

import java.util.List;
import io.ontoaxis.object.dto.ObjectSecurityPreviewDTO;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 权限预览结果。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "权限预览结果")
public record ObjectSecurityPreviewVO(
		@Schema(description = "对象策略是否允许", requiredMode = Schema.RequiredMode.REQUIRED) boolean allowed,
		@Schema(description = "命中规则名称", requiredMode = Schema.RequiredMode.REQUIRED) List<String> rules,
		@Schema(description = "原因", requiredMode = Schema.RequiredMode.REQUIRED) String reason,
		@Schema(description = "明文属性", requiredMode = Schema.RequiredMode.REQUIRED) List<String> plain,
		@Schema(description = "脱敏属性", requiredMode = Schema.RequiredMode.REQUIRED) List<String> masked,
		@Schema(description = "可查询属性", requiredMode = Schema.RequiredMode.REQUIRED) List<String> searchable,
		@Schema(description = "命中规则允许的操作，提交时仍须校验对象变化",
				requiredMode = Schema.RequiredMode.REQUIRED) List<String> operations,
		@Schema(description = "命中规则可能允许写入的属性", requiredMode = Schema.RequiredMode.REQUIRED) List<String> editable) {

	/** 返回策略视图。 */
	public static ObjectSecurityPreviewVO from(ObjectSecurityPreviewDTO v) {
		return new ObjectSecurityPreviewVO(v.allowed(), v.rules(), v.reason(), v.plain(), v.masked(), v.searchable(),
				v.operations(), v.editable());
	}
}
