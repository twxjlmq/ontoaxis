package io.ontoaxis.dataset.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

/**
 * 客户端仅指定已保存的管道和并发版本，输出与查询从规则图生成。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "部署管道及其输出数据集")
public record DatasetDeployVO(
		@NotBlank @Size(max = 36) @Schema(description = "管道标识",
				requiredMode = Schema.RequiredMode.REQUIRED) String flowId,
		@PositiveOrZero @Schema(description = "管道并发版本", requiredMode = Schema.RequiredMode.REQUIRED) long version) {
}
