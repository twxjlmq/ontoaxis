package io.ontoaxis.platform.enums;

import com.fasterxml.jackson.annotation.JsonValue;
import io.ontoaxis.core.SupportLabelValue;
import io.ontoaxis.core.SupportLabelValueDescription;
import io.swagger.v3.oas.annotations.media.Schema;
import org.springframework.core.annotation.Order;

/**
 * 统一导航菜单类型，使用稳定名称序列化及持久化，不保存序号。
 * <p>
 * 按钮作为页面的操作绑定独立配置，不作为导航节点。名称及说明通过菜单类型选项接口提供给前端。
 * </p>
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "导航菜单类型：APPLICATION应用、DIRECTORY目录、PAGE页面；按钮在页面operations中配置", enumAsRef = true)
public enum MenuType implements SupportLabelValueDescription<String> {

	/** 最左侧应用入口，只允许作为根节点。 */
	APPLICATION("应用", "显示在最左侧应用栏，作为根节点，内部配置目录和页面。"),

	/** 应用内部的菜单目录，可包含目录和页面。 */
	DIRECTORY("目录", "位于应用或目录下，用于组织页面，不绑定页面路由或按钮操作。"),

	/** 绑定前端路由和页面访问权限的叶节点。 */
	PAGE("页面", "位于应用或目录下，填写前端路由和页面访问权限，在页面下配置按钮操作。");

	private final String label;

	private final String description;

	/**
	 * 定义统一展示元数据。
	 * @param label 展示名称
	 * @param description 配置说明
	 */
	MenuType(String label, String description) {
		this.label = label;
		this.description = description;
	}

	@Override
	@JsonValue
	public String getValue() {
		return name();
	}

	/**
	 * @return 统一的中文展示名称
	 */
	@Override
	public String getLabel() {
		return this.label;
	}

	/**
	 * @return 当前类型的配置说明
	 */
	@Override
	public String getDescription() {
		return this.description;
	}

	/**
	 * @return 当前类型是否允许包含子目录或页面
	 */
	public boolean canContainChildren() {
		return this == APPLICATION || this == DIRECTORY;
	}

}
