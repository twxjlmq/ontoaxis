package io.ontoaxis.automation.vo;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 当前有审核资格的同签发者用户。
 *
 * @param subject 用户标识
 * @param name 显示姓名
 * @author 乌草坡
 * @since 0.1.0
 */
public record ReviewerVO(@Schema(description = "用户标识", requiredMode = Schema.RequiredMode.REQUIRED) String subject,
		@Schema(description = "显示姓名", requiredMode = Schema.RequiredMode.REQUIRED) String name) {
}
