package io.ontoaxis.wiki.vo;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import io.ontoaxis.core.validation.EnumValue;
import io.ontoaxis.wiki.dto.WikiReferenceDTO;
import io.ontoaxis.wiki.enums.WikiKind;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 本体或函数引用。
 *
 * @param kind 引用类别
 * @param refId 目标标识
 * @param property 属性编码，非属性引用传空串
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "本体或函数引用")
public record WikiReferenceVO(
		@NotNull @EnumValue(enumClass = WikiKind.class) @Schema(description = "引用类别", implementation = WikiKind.class,
				requiredMode = Schema.RequiredMode.REQUIRED) String kind,
		@NotBlank @Size(max = 36) @Schema(description = "目标标识",
				requiredMode = Schema.RequiredMode.REQUIRED) String refId,
		@NotNull @Size(max = 128) @Schema(description = "属性编码，非属性引用传空串",
				requiredMode = Schema.RequiredMode.REQUIRED) String property) {

	/**
	 * @param item 服务返回的本体或函数引用
	 * @return 接口视图
	 */
	public static WikiReferenceVO from(WikiReferenceDTO item) {
		return new WikiReferenceVO(item.kind(), item.refId(), item.property());
	}

	/**
	 * @return 业务服务使用的本体或函数引用
	 */
	public WikiReferenceDTO toDTO() {
		return new WikiReferenceDTO(kind, refId, property);
	}
}
