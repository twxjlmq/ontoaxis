package io.ontoaxis.access.vo;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 凭据的版本前置条件。
 *
 * @param version 待操作的版本
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "凭据的版本前置条件")
public record CredentialVersionVO(@Schema(description = "待操作的版本",
		requiredMode = Schema.RequiredMode.REQUIRED) @NotNull @PositiveOrZero Long version) {

}
