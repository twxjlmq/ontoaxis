package io.ontoaxis.basic.vo;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 绑定群组。
 *
 * @param groupId 群组标识
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "绑定群组")
public record BindGroupVO(@Schema(description = "群组标识",
		requiredMode = Schema.RequiredMode.REQUIRED) @NotBlank @Size(max = 255) String groupId) {

}
