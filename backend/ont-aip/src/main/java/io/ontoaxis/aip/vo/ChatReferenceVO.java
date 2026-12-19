package io.ontoaxis.aip.vo;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import io.ontoaxis.aip.dto.ChatReferenceDTO;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 知识引用。
 *
 * @param id 词条标识
 * @param release 发布序号
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "知识引用")
public record ChatReferenceVO(
		@NotBlank @Size(max = 36) @Schema(description = "词条标识", requiredMode = Schema.RequiredMode.REQUIRED) String id,
		@NotNull @Positive @Schema(description = "发布序号", requiredMode = Schema.RequiredMode.REQUIRED) Long release) {

	/**
	 * @return 业务服务使用的知识引用
	 */
	public ChatReferenceDTO toDTO() {
		return new ChatReferenceDTO(id, release);
	}
}
