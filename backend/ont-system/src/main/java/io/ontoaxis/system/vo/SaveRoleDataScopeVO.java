package io.ontoaxis.system.vo;

import java.util.List;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import io.ontoaxis.platform.security.policy.DataScopeMode;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 数据范围保存请求。
 *
 * @param mode 范围模式
 * @param userIds 自定义用户稳定标识
 * @param departmentIds 自定义部门稳定标识
 * @param version 预期独立范围版本
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "数据范围保存请求。")
public record SaveRoleDataScopeVO(
		@Schema(description = "范围模式", requiredMode = Schema.RequiredMode.REQUIRED) @NotNull DataScopeMode mode,
		@Schema(description = "自定义用户稳定标识",
				requiredMode = Schema.RequiredMode.REQUIRED) @NotNull @Size(max = 100) List<String> userIds,
		@Schema(description = "自定义部门稳定标识",
				requiredMode = Schema.RequiredMode.REQUIRED) @NotNull @Size(max = 100) List<String> departmentIds,
		@Schema(description = "预期独立范围版本",
				requiredMode = Schema.RequiredMode.REQUIRED) @NotNull @PositiveOrZero Long version) {
}
