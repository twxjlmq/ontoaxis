package io.ontoaxis.basic.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import io.ontoaxis.core.entity.BaseEntity;

/**
 * 映射 sys_menu_route 的JPA持久化状态，不直接作为HTTP响应或变更事件快照。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Entity
@Table(name = "sys_menu_route", comment = "系统菜单路由表")
public class SysMenuRoute implements BaseEntity {

	/** 所属菜单标识。 */
	@Id
	@Column(name = "menu_id", length = 50, nullable = false, comment = "所属菜单标识")
	private String menuId;

	/** 站内绝对路由路径，不代表后端页面注册。 */
	@Column(name = "route_path", length = 256, nullable = false, comment = "站内绝对路由路径，不代表后端页面注册")
	private String routePath;

	/** 已注册页面读取权限编码。 */
	@Column(name = "access_permission_code", length = 128, nullable = false, comment = "已注册页面读取权限编码")
	private String accessPermissionCode;

	/** JPA实例化入口，业务使用仓储创建并映射不可变快照。 */
	public SysMenuRoute() {
	}

	/**
	 * @return 所属菜单标识
	 */
	public String getMenuId() {
		return this.menuId;
	}

	/**
	 * @param menuId 所属菜单标识
	 */
	public void setMenuId(String menuId) {
		this.menuId = menuId;
	}

	/**
	 * @return 站内绝对路由路径，不代表后端页面注册
	 */
	public String getRoutePath() {
		return this.routePath;
	}

	/**
	 * @param routePath 站内绝对路由路径，不代表后端页面注册
	 */
	public void setRoutePath(String routePath) {
		this.routePath = routePath;
	}

	/**
	 * @return 已注册页面读取权限编码
	 */
	public String getAccessPermissionCode() {
		return this.accessPermissionCode;
	}

	/**
	 * @param accessPermissionCode 已注册页面读取权限编码
	 */
	public void setAccessPermissionCode(String accessPermissionCode) {
		this.accessPermissionCode = accessPermissionCode;
	}

	@Override
	public String getId() {
		return this.menuId;
	}

	@Override
	public void setId(String id) {
		this.menuId = id;
	}

}
