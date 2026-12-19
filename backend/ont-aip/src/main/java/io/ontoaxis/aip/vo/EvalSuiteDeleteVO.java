package io.ontoaxis.aip.vo;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 按修订移除套件。
 *
 * @param version 当前修订号
 * @author 乌草坡
 * @since 0.1.0
 */
public record EvalSuiteDeleteVO(
		@Schema(description = "当前修订号", requiredMode = Schema.RequiredMode.REQUIRED) long version) {

}
