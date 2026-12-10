package io.ontoaxis.basic.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

/**
 * 映射 sys_role_data_scope_target 的JPA持久化状态，不直接作为HTTP响应或变更事件快照。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Entity
@jakarta.persistence.Access(jakarta.persistence.AccessType.FIELD)
@Table(name = "sys_role_data_scope_target", comment = "系统角色数据范围目标表")
public class SysRoleDataScopeTarget extends io.ontoaxis.core.entity.AbstractRecordEntity {

	/** 所属角色范围，定义删除时级联移除。 */
	@Column(name = "role_id", length = 50, nullable = false, comment = "所属角色范围，定义删除时级联移除")
	private String roleId;

	/** 目标为身份平台用户USER或部门群组DEPARTMENT。 */
	@Column(name = "target_type", length = 16, nullable = false, comment = "目标为身份平台用户USER或部门群组DEPARTMENT")
	private String targetType;

	/** 身份平台稳定用户主体或群组ID，不使用用户名关联。 */
	@Column(name = "target_id", length = 255, nullable = false, comment = "身份平台稳定用户主体或群组ID，不使用用户名关联")
	private String targetId;

	/** 配置时用户名显示快照，仅用户目标使用。 */
	@Column(name = "username", length = 255, nullable = false, comment = "配置时用户名显示快照，仅用户目标使用")
	private String username;

	/** 配置时姓名或部门名称快照。 */
	@Column(name = "display_name", length = 255, nullable = false, comment = "配置时姓名或部门名称快照")
	private String displayName;

	/** 配置时用户启用状态快照，运行时仍核实目录。 */
	@Column(name = "enabled", nullable = false, comment = "配置时用户启用状态快照，运行时仍核实目录")
	private Boolean enabled;

	/** 配置时部门父节点ID快照。 */
	@Column(name = "parent_id", length = 255, comment = "配置时部门父节点ID快照")
	private String parentId;

	/** 配置时部门完整路径快照，用于显示而非授权匹配。 */
	@Column(name = "path", length = 2048, nullable = false, comment = "配置时部门完整路径快照，用于显示而非授权匹配")
	private String path;

	/** 配置时部门是否存在下级的显示快照。 */
	@Column(name = "has_children", nullable = false, comment = "配置时部门是否存在下级的显示快照")
	private Boolean hasChildren;

	/** JPA实例化入口，业务使用仓储创建并映射不可变快照。 */
	public SysRoleDataScopeTarget() {
	}

	/**
	 * @return 所属角色范围，定义删除时级联移除
	 */
	public String getRoleId() {
		return this.roleId;
	}

	/**
	 * @param roleId 所属角色范围，定义删除时级联移除
	 */
	public void setRoleId(String roleId) {
		this.roleId = roleId;
	}

	/**
	 * @return 目标为身份平台用户USER或部门群组DEPARTMENT
	 */
	public String getTargetType() {
		return this.targetType;
	}

	/**
	 * @param targetType 目标为身份平台用户USER或部门群组DEPARTMENT
	 */
	public void setTargetType(String targetType) {
		this.targetType = targetType;
	}

	/**
	 * @return 身份平台稳定用户主体或群组ID，不使用用户名关联
	 */
	public String getTargetId() {
		return this.targetId;
	}

	/**
	 * @param targetId 身份平台稳定用户主体或群组ID，不使用用户名关联
	 */
	public void setTargetId(String targetId) {
		this.targetId = targetId;
	}

	/**
	 * @return 配置时用户名显示快照，仅用户目标使用
	 */
	public String getUsername() {
		return this.username;
	}

	/**
	 * @param username 配置时用户名显示快照，仅用户目标使用
	 */
	public void setUsername(String username) {
		this.username = username;
	}

	/**
	 * @return 配置时姓名或部门名称快照
	 */
	public String getDisplayName() {
		return this.displayName;
	}

	/**
	 * @param displayName 配置时姓名或部门名称快照
	 */
	public void setDisplayName(String displayName) {
		this.displayName = displayName;
	}

	/**
	 * @return 配置时用户启用状态快照，运行时仍核实目录
	 */
	public Boolean getEnabled() {
		return this.enabled;
	}

	/**
	 * @param enabled 配置时用户启用状态快照，运行时仍核实目录
	 */
	public void setEnabled(Boolean enabled) {
		this.enabled = enabled;
	}

	/**
	 * @return 配置时部门父节点ID快照
	 */
	public String getParentId() {
		return this.parentId;
	}

	/**
	 * @param parentId 配置时部门父节点ID快照
	 */
	public void setParentId(String parentId) {
		this.parentId = parentId;
	}

	/**
	 * @return 配置时部门完整路径快照，用于显示而非授权匹配
	 */
	public String getPath() {
		return this.path;
	}

	/**
	 * @param path 配置时部门完整路径快照，用于显示而非授权匹配
	 */
	public void setPath(String path) {
		this.path = path;
	}

	/**
	 * @return 配置时部门是否存在下级的显示快照
	 */
	public Boolean getHasChildren() {
		return this.hasChildren;
	}

	/**
	 * @param hasChildren 配置时部门是否存在下级的显示快照
	 */
	public void setHasChildren(Boolean hasChildren) {
		this.hasChildren = hasChildren;
	}

}
