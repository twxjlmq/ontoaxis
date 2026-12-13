package io.ontoaxis.basic.entity;

import java.io.Serializable;

import io.ontoaxis.core.entity.OntoEntity;
import jakarta.persistence.Column;
import io.ontoaxis.core.Auditable;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;

/**
 * 映射 sys_role_permission 的JPA持久化状态，不直接作为HTTP响应或变更事件快照。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Entity
@Table(name = "sys_role_permission", comment = "系统角色权限关联表")
@IdClass(SysRolePermission.Key.class)
public class SysRolePermission implements OntoEntity<SysRolePermission.Key>, Auditable {

	/** 被授权的业务角色UUID格式字符串主键。 */
	@Id
	@Column(name = "role_id", length = 50, nullable = false, comment = "被授权的业务角色UUID格式字符串主键")
	private String roleId;

	/** 授予角色的功能权限UUID格式字符串主键。 */
	@Id
	@Column(name = "permission_id", length = 50, nullable = false, comment = "授予角色的功能权限UUID格式字符串主键")
	private String permissionId;

	/** JPA实例化入口，业务使用仓储创建并映射不可变快照。 */
	public SysRolePermission() {
	}

	/**
	 * @return 被授权的业务角色UUID格式字符串主键
	 */
	public String getRoleId() {
		return this.roleId;
	}

	/**
	 * @param roleId 被授权的业务角色UUID格式字符串主键
	 */
	public void setRoleId(String roleId) {
		this.roleId = roleId;
	}

	/**
	 * @return 授予角色的功能权限UUID格式字符串主键
	 */
	public String getPermissionId() {
		return this.permissionId;
	}

	/**
	 * @param permissionId 授予角色的功能权限UUID格式字符串主键
	 */
	public void setPermissionId(String permissionId) {
		this.permissionId = permissionId;
	}

	/**
	 * 关联表复合主键；仅供JPA定位实体，不作为对外接口参数。
	 *
	 * @param roleId 主键组成部分
	 * @param permissionId 主键组成部分
	 * @author 乌草坡
	 * @since 0.1.0
	 */
	public record Key(String roleId, String permissionId) implements Serializable {
	}

	@Override
	public Key getId() {
		return new Key(this.roleId, this.permissionId);
	}

	@Override
	public void setId(Key id) {
		this.roleId = id.roleId();
		this.permissionId = id.permissionId();
	}

}
