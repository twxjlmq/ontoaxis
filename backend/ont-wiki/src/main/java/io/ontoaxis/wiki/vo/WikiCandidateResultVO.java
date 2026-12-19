package io.ontoaxis.wiki.vo;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 知识整理结果。
 *
 * @param article 新草稿或原有词条
 * @param duplicate 是否已有同一来源
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "知识整理结果")
public record WikiCandidateResultVO(
		@Schema(description = "新草稿或原有词条", requiredMode = Schema.RequiredMode.REQUIRED) WikiDetailVO article,
		@Schema(description = "是否已有同一来源", requiredMode = Schema.RequiredMode.REQUIRED) boolean duplicate) {

}
