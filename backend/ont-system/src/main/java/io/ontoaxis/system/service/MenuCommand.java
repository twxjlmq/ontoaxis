package io.ontoaxis.system.service;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

/**
 * 菜单创建或完整替换所需的配置。
 *
 * @param parentId 父目录标识，根节点为空
 * @param kind DIRECTORY或ENTRY
 * @param name 不超过八十字的显示名称
 * @param icon 受支持的图标编码
 * @param sortOrder 同级排序值
 * @param enabled 是否启用导航展示
 * @param entryCode 受控页面入口，目录必须为空
 * @param version 修改时的预期版本，创建可为空
 * @author 乌草坡
 * @since 0.1.0-SNAPSHOT
 */
public record MenuCommand(@Size(max = 36) String parentId, @NotBlank @Pattern(regexp = "DIRECTORY|ENTRY") String kind,
		@NotBlank @Size(max = 80) String name, @NotBlank @Size(max = 40) String icon, @NotNull Integer sortOrder,
		@NotNull Boolean enabled, @Size(max = 120) String entryCode, @PositiveOrZero Integer version) {
}
