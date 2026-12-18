package io.ontoaxis.dataconnection.vo;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 申请授权的飞书云文档。
 *
 * @param target 新版云文档链接
 * @param version 编辑时的来源版本，新建填零
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "请求飞书文档授权")
public record StartFeishuLoginVO(
		@NotBlank @Size(max = 1024) @Schema(description = "飞书文档链接",
				requiredMode = Schema.RequiredMode.REQUIRED) String target,
		@NotNull @PositiveOrZero @Schema(description = "当前来源版本",
				requiredMode = Schema.RequiredMode.REQUIRED) Long version) {
}
