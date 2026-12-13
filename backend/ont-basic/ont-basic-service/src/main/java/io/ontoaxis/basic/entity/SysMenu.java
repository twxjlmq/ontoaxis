package io.ontoaxis.basic.entity;

import io.ontoaxis.core.entity.AbstractRecordEntity;
import jakarta.persistence.Column;
import io.ontoaxis.core.Auditable;

import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import org.hibernate.annotations.ColumnDefault;

/**
 * 系统菜单实体类
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Entity
@jakarta.persistence.Access(jakarta.persistence.AccessType.FIELD)
@Table(name = "sys_menu", comment = "系统菜单表")
public class SysMenu extends AbstractRecordEntity implements Auditable {

	/**
	 * 父目录标识，根节点为空。
	 */
	@Column(name = "parent_id", length = 50, comment = "父菜单ID")
	private String parentId;

	/**
	 * 菜单类型稳定编码：APPLICATION应用、DIRECTORY目录、PAGE页面；按钮独立配置。
	 */
	@Column(name = "menu_type", length = 16, nullable = false, comment = "类型")
	@ColumnDefault("'PAGE'")
	private String menuType;

	/**
	 * 菜单展示名称。
	 */
	@Column(name = "name", length = 80, nullable = false, comment = "名称")
	private String name;

	/**
	 * 受支持的图标编码。
	 */
	@Column(name = "icon", length = 40, nullable = false, comment = "图标")
	private String icon;

	/**
	 * 同级菜单排序，按标识稳定打破同序。
	 */
	@Column(name = "sort_order", nullable = false, comment = "序号")
	private Integer sortOrder;

	/**
	 * 是否启用导航展示，不影响功能权限。
	 */
	@Column(name = "enabled", nullable = false, comment = "是否启用")
	private Boolean enabled;

	/**
	 * 受控入口编码，目录必须为空。
	 */
	@Column(name = "entry_code", length = 120, comment = "编码")
	private String entryCode;

	/**
	 * 乐观锁版本，每次编辑递增。
	 */
	@Version
	@Column(name = "version", nullable = false, comment = "锁版本")
	private Integer version;

	/**
	 * @return 父目录标识，根节点为空
	 */
	public String getParentId() {
		return this.parentId;
	}

	/**
	 * @param parentId 父目录标识，根节点为空
	 */
	public void setParentId(String parentId) {
		this.parentId = parentId;
	}

	/**
	 * @return 菜单类型稳定编码：APPLICATION应用、DIRECTORY目录、PAGE页面；按钮独立配置
	 */
	public String getMenuType() {
		return this.menuType;
	}

	/**
	 * @param menuType 菜单类型稳定编码：APPLICATION应用、DIRECTORY目录、PAGE页面；按钮独立配置
	 */
	public void setMenuType(String menuType) {
		this.menuType = menuType;
	}

	/**
	 * @return 菜单展示名称
	 */
	public String getName() {
		return this.name;
	}

	/**
	 * @param name 菜单展示名称
	 */
	public void setName(String name) {
		this.name = name;
	}

	/**
	 * @return 受支持的图标编码
	 */
	public String getIcon() {
		return this.icon;
	}

	/**
	 * @param icon 受支持的图标编码
	 */
	public void setIcon(String icon) {
		this.icon = icon;
	}

	/**
	 * @return 同级菜单排序，按标识稳定打破同序
	 */
	public Integer getSortOrder() {
		return this.sortOrder;
	}

	/**
	 * @param sortOrder 同级菜单排序，按标识稳定打破同序
	 */
	public void setSortOrder(Integer sortOrder) {
		this.sortOrder = sortOrder;
	}

	/**
	 * @return 是否启用导航展示，不影响功能权限
	 */
	public Boolean getEnabled() {
		return this.enabled;
	}

	/**
	 * @param enabled 是否启用导航展示，不影响功能权限
	 */
	public void setEnabled(Boolean enabled) {
		this.enabled = enabled;
	}

	/**
	 * @return 受控入口编码，目录必须为空
	 */
	public String getEntryCode() {
		return this.entryCode;
	}

	/**
	 * @param entryCode 受控入口编码，目录必须为空
	 */
	public void setEntryCode(String entryCode) {
		this.entryCode = entryCode;
	}

	/**
	 * @return 乐观锁版本，每次编辑递增
	 */
	public Integer getVersion() {
		return this.version;
	}

	/**
	 * @param version 乐观锁版本，每次编辑递增
	 */
	public void setVersion(Integer version) {
		this.version = version;
	}

	/**
	 * 页面路由聚合配置，不是菜单主表字段。
	 */
	@jakarta.persistence.Transient
	private String routePath;

	/**
	 * 页面读取权限。
	 */
	@jakarta.persistence.Transient
	private String accessPermissionCode;

	/**
	 * 当前菜单的不可变操作绑定。
	 */
	@jakarta.persistence.Transient
	private java.util.List<io.ontoaxis.core.dto.MenuOperationBindingDTO> operations = java.util.List.of();

	/**
	 * @return 页面路由
	 */
	public String getRoutePath() {
		return this.routePath;
	}

	/**
	 * @param routePath 页面路由
	 */
	public void setRoutePath(String routePath) {
		this.routePath = routePath;
	}

	/**
	 * @return 页面读取权限
	 */
	public String getAccessPermissionCode() {
		return this.accessPermissionCode;
	}

	/**
	 * @param accessPermissionCode 页面读取权限
	 */
	public void setAccessPermissionCode(String accessPermissionCode) {
		this.accessPermissionCode = accessPermissionCode;
	}

	/**
	 * @return 独立操作绑定
	 */
	public java.util.List<io.ontoaxis.core.dto.MenuOperationBindingDTO> getOperations() {
		return this.operations;
	}

	/**
	 * @param operations 完整操作绑定
	 */
	public void setOperations(java.util.List<io.ontoaxis.core.dto.MenuOperationBindingDTO> operations) {
		this.operations = java.util.List.copyOf(operations);
	}

}
