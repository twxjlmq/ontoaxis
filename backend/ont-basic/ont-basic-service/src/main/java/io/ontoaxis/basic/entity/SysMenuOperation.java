package io.ontoaxis.basic.entity;

import java.io.Serializable;

import io.ontoaxis.core.entity.OntoEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;

/**
 * 映射 sys_menu_operation 的JPA持久化状态，不直接作为HTTP响应或变更事件快照。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Entity
@Table(name = "sys_menu_operation", comment = "系统菜单操作权限表")
@IdClass(SysMenuOperation.Key.class)
public class SysMenuOperation implements OntoEntity<SysMenuOperation.Key> {

	/**
	 * 所属菜单标识。
	 */
	@Id
	@Column(name = "menu_id", length = 50, nullable = false, comment = "所属菜单标识")
	private String menuId;

	/**
	 * 关联操作类型，引用时禁止删除。
	 */
	@Id
	@Column(name = "operation_type_id", length = 50, nullable = false, comment = "关联操作类型，引用时禁止删除")
	private String operationTypeId;

	/**
	 * 当前菜单中的操作展示名称。
	 */
	@Column(name = "name", length = 80, nullable = false, comment = "当前菜单中的操作展示名称")
	private String name;

	/**
	 * 已实现后端功能权限编码。
	 */
	@Column(name = "permission_code", length = 128, nullable = false, comment = "已实现后端功能权限编码")
	private String permissionCode;

	/**
	 * 当前菜单操作是否启用，不改变权限本身。
	 */
	@Column(name = "enabled", nullable = false, comment = "当前菜单操作是否启用，不改变权限本身")
	private Boolean enabled;

	/**
	 * 同级操作排序值。
	 */
	@Column(name = "sort_order", nullable = false, comment = "同级操作排序值")
	private Integer sortOrder;

	/**
	 * JPA实例化入口，业务使用仓储创建并映射不可变快照。
	 */
	public SysMenuOperation() {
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
	 * @return 关联操作类型，引用时禁止删除
	 */
	public String getOperationTypeId() {
		return this.operationTypeId;
	}

	/**
	 * @param operationTypeId 关联操作类型，引用时禁止删除
	 */
	public void setOperationTypeId(String operationTypeId) {
		this.operationTypeId = operationTypeId;
	}

	/**
	 * @return 当前菜单中的操作展示名称
	 */
	public String getName() {
		return this.name;
	}

	/**
	 * @param name 当前菜单中的操作展示名称
	 */
	public void setName(String name) {
		this.name = name;
	}

	/**
	 * @return 已实现后端功能权限编码
	 */
	public String getPermissionCode() {
		return this.permissionCode;
	}

	/**
	 * @param permissionCode 已实现后端功能权限编码
	 */
	public void setPermissionCode(String permissionCode) {
		this.permissionCode = permissionCode;
	}

	/**
	 * @return 当前菜单操作是否启用，不改变权限本身
	 */
	public Boolean getEnabled() {
		return this.enabled;
	}

	/**
	 * @param enabled 当前菜单操作是否启用，不改变权限本身
	 */
	public void setEnabled(Boolean enabled) {
		this.enabled = enabled;
	}

	/**
	 * @return 同级操作排序值
	 */
	public Integer getSortOrder() {
		return this.sortOrder;
	}

	/**
	 * @param sortOrder 同级操作排序值
	 */
	public void setSortOrder(Integer sortOrder) {
		this.sortOrder = sortOrder;
	}

	/**
	 * 关联表复合主键；仅供JPA定位实体，不作为对外接口参数。
	 *
	 * @param menuId 主键组成部分
	 * @param operationTypeId 主键组成部分
	 * @author 乌草坡
	 * @since 0.1.0
	 */
	public record Key(String menuId, String operationTypeId) implements Serializable {
	}

	@Override
	public Key getId() {
		return new Key(this.menuId, this.operationTypeId);
	}

	@Override
	public void setId(Key id) {
		this.menuId = id.menuId();
		this.operationTypeId = id.operationTypeId();
	}

}
