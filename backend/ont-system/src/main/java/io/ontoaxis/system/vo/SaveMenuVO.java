package io.ontoaxis.system.vo;

import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import io.ontoaxis.platform.enums.MenuType;
import io.ontoaxis.platform.validation.EnumValue;
import io.ontoaxis.system.dto.MenuCommandDTO;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 创建菜单或整体更新菜单配置；应用、目录、页面使用明确类型，按钮在页面下独立配置。
 *
 * @param parentId 父菜单稳定标识；应用必须为空，目录和页面必须选择所属应用或目录
 * @param menuType APPLICATION应用、DIRECTORY目录、PAGE页面；按钮在operations中配置
 * @param name 菜单显示名称，显示在应用栏或导航中，最多80个字符
 * @param icon 已支持图标的稳定标识，可通过图标选择器选取，最多40个字符
 * @param sortOrder 同级显示顺序，范围0至100000，数值越小越靠前
 * @param enabled 是否启用当前节点；停用隐藏该节点及其子树，不自动撤销已授予的权限
 * @param entryCode 已废弃的保留入口编码，不参与路由或授权；新配置留空，应用和目录必须为空
 * @param version 更新时必填的当前菜单版本；创建时省略，过期版本返回409
 * @param routePath 页面必填的已实现前端绝对路径，例如/system/roles；应用和目录必须为空，不接受外部地址、查询参数或片段
 * @param accessPermissionCode 页面必填的已注册且启用的读取权限编码，例如system:role:read；应用和目录必须为空
 * @param operations 仅页面可配置的按钮操作；最多50项，同一操作类型不能重复；省略或空列表表示无操作，更新时整体替换
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "创建菜单或整体更新菜单配置；应用、目录、页面使用明确类型，按钮在页面下独立配置。")
public record SaveMenuVO(
		@Schema(description = "父菜单稳定标识；应用必须为空，目录和页面必须选择所属应用或目录", requiredMode = Schema.RequiredMode.NOT_REQUIRED,
				nullable = true) @Size(max = 36) String parentId,
		@Schema(description = "菜单类型：APPLICATION应用、DIRECTORY目录、PAGE页面；按钮通过operations配置", implementation = MenuType.class,
				requiredMode = Schema.RequiredMode.REQUIRED) @NotBlank @EnumValue(
						enumClass = MenuType.class) String menuType,
		@Schema(description = "菜单显示名称，显示在应用栏或导航中，最多80个字符",
				requiredMode = Schema.RequiredMode.REQUIRED) @NotBlank @Size(max = 80) String name,
		@Schema(description = "已支持图标的稳定标识，可通过图标选择器选取，最多40个字符",
				requiredMode = Schema.RequiredMode.REQUIRED) @NotBlank @Size(max = 40) String icon,
		@Schema(description = "同级显示顺序，范围0至100000，数值越小越靠前",
				requiredMode = Schema.RequiredMode.REQUIRED) @NotNull @Min(0) @Max(100000) Integer sortOrder,
		@Schema(description = "是否启用当前节点；停用隐藏该节点及其子树，不自动撤销已授予的权限",
				requiredMode = Schema.RequiredMode.REQUIRED) @NotNull Boolean enabled,
		@Schema(deprecated = true, description = "已废弃的保留入口编码，不参与路由或授权；新配置留空，应用和目录必须为空",
				requiredMode = Schema.RequiredMode.NOT_REQUIRED, nullable = true) @Size(max = 120) String entryCode,
		@Schema(description = "更新时必填的当前菜单版本；创建时省略，过期版本返回409", requiredMode = Schema.RequiredMode.NOT_REQUIRED,
				nullable = true) @PositiveOrZero Integer version,
		@Schema(description = "页面必填的已实现前端绝对路径，例如/system/roles；应用和目录必须为空，不接受外部地址、查询参数或片段",
				requiredMode = Schema.RequiredMode.NOT_REQUIRED, nullable = true) @Size(max = 256) String routePath,
		@Schema(description = "页面必填的已注册且启用的读取权限编码，例如system:role:read；应用和目录必须为空",
				requiredMode = Schema.RequiredMode.NOT_REQUIRED,
				nullable = true) @Size(max = 128) String accessPermissionCode,
		@Schema(description = "仅页面可配置的按钮操作；最多50项，同一操作类型不能重复；省略或空列表表示无操作，更新时整体替换",
				requiredMode = Schema.RequiredMode.NOT_REQUIRED,
				nullable = true) @Size(max = 50) List<@Valid MenuOperationVO> operations) {
	public SaveMenuVO {
		operations = operations == null ? List.of() : List.copyOf(operations);
	}

	/**
	 * 创建未携带页面路由和操作配置的菜单请求，供已有 Java 调用方使用。
	 * <p>
	 * 页面类型仍须通过完整构造器提供合法路由和访问权限，不能使用本构造器绕过服务端校验。
	 * </p>
	 * @param parentId 父菜单标识；应用为空，目录和页面指定所属父节点
	 * @param menuType 菜单类型编码：APPLICATION、DIRECTORY 或 PAGE
	 * @param name 菜单显示名称
	 * @param icon 已支持图标的稳定标识
	 * @param sortOrder 同级菜单显示顺序，数值越小越靠前
	 * @param enabled 是否启用当前菜单节点
	 * @param entryCode 已废弃的保留入口编码，新配置留空
	 * @param version 更新时的当前菜单版本，创建时可省略
	 */
	public SaveMenuVO(String parentId, String menuType, String name, String icon, Integer sortOrder, Boolean enabled,
			String entryCode, Integer version) {
		this(parentId, menuType, name, icon, sortOrder, enabled, entryCode, version, null, null, List.of());
	}

	/**
	 * 转换为服务层传输对象，不携带HTTP绑定职责。
	 * @return 保持字段语义的业务输入
	 */
	public MenuCommandDTO toDTO() {
		return new MenuCommandDTO(parentId, MenuType.valueOf(menuType), name, icon, sortOrder, enabled, entryCode,
				version, routePath, accessPermissionCode, operations.stream().map(MenuOperationVO::toDTO).toList());
	}
}
