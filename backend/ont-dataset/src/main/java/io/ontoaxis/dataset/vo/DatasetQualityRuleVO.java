package io.ontoaxis.dataset.vo;

import io.ontoaxis.dataset.dto.DatasetQualityRuleDTO;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;

/**
 * 同一发布版本下独立编辑的行数检查规则。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "数据集质量检查规则")
public record DatasetQualityRuleVO(
		@Schema(description = "发布版本", requiredMode = Schema.RequiredMode.REQUIRED) @NotNull Long revision,
		@Schema(description = "规则版本，首次配置传零", requiredMode = Schema.RequiredMode.REQUIRED) @NotNull Long version,
		@Schema(description = "最少行数", requiredMode = Schema.RequiredMode.REQUIRED) @NotNull Integer minimumRows,
		@Schema(description = "最多行数，零表示不限", requiredMode = Schema.RequiredMode.REQUIRED) @NotNull Integer maximumRows,
		@Schema(description = "允许的行数变动百分比，范围 0 到 100，零表示关闭",
				requiredMode = Schema.RequiredMode.REQUIRED) @NotNull Integer changePercent) {
	/** 转换提交的规则，版本由服务端校验和推进。 */
	public DatasetQualityRuleDTO toDTO() {
		return new DatasetQualityRuleDTO(revision, version, minimumRows, maximumRows, changePercent);
	}

	/** 生成规则回显。 */
	static DatasetQualityRuleVO from(DatasetQualityRuleDTO rule) {
		return new DatasetQualityRuleVO(rule.revision(), rule.version(), rule.minimumRows(), rule.maximumRows(),
				rule.changePercent());
	}
}
