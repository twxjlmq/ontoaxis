package io.ontoaxis.basic.entity;

import jakarta.persistence.Access;
import jakarta.persistence.AccessType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

import io.ontoaxis.core.Auditable;
import io.ontoaxis.core.entity.AbstractRecordCreatorEntity;

/**
 * 业务角色与身份平台群组的绑定，不保存群组成员。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Entity
@Access(AccessType.FIELD)
@Table(name = "sys_role_group", comment = "业务角色与直属群组的映射")
public class SysRoleGroup extends AbstractRecordCreatorEntity implements Auditable {

	@Column(name = "role_id", length = 50, nullable = false, comment = "本枢业务角色标识")
	private String roleId;

	@Column(name = "issuer", length = 512, nullable = false, comment = "可信身份签发者")
	private String issuer;

	@Column(name = "group_id", length = 255, nullable = false, comment = "直属群组稳定标识")
	private String groupId;

	@Column(name = "group_path", columnDefinition = "text", nullable = false, comment = "绑定时群组路径，仅供目录不可用时展示")
	private String groupPath;

	/**
	 * @return 关联的本枢角色标识
	 */
	public String getRoleId() {
		return this.roleId;
	}

	/**
	 * @param roleId 关联的本枢角色标识
	 */
	public void setRoleId(String roleId) {
		this.roleId = roleId;
	}

	/**
	 * @return 身份平台签发者
	 */
	public String getIssuer() {
		return this.issuer;
	}

	/**
	 * @param issuer 身份平台签发者
	 */
	public void setIssuer(String issuer) {
		this.issuer = issuer;
	}

	/**
	 * @return 身份平台直属群组标识
	 */
	public String getGroupId() {
		return this.groupId;
	}

	/**
	 * @param groupId 身份平台直属群组标识
	 */
	public void setGroupId(String groupId) {
		this.groupId = groupId;
	}

	/**
	 * @return 仅用于回显的绑定时群组路径
	 */
	public String getGroupPath() {
		return this.groupPath;
	}

	/**
	 * @param groupPath 仅用于回显的绑定时群组路径
	 */
	public void setGroupPath(String groupPath) {
		this.groupPath = groupPath;
	}

}
