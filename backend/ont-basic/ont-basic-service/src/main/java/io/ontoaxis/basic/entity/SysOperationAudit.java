package io.ontoaxis.basic.entity;

import java.time.OffsetDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/**
 * 映射 sys_operation_audit 的JPA持久化状态，不直接作为HTTP响应或变更事件快照。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Entity
@jakarta.persistence.Access(jakarta.persistence.AccessType.FIELD)
@Table(name = "sys_operation_audit", comment = "系统操作审计表")
public class SysOperationAudit extends io.ontoaxis.core.entity.AbstractRecordEntity {

	/** 业务资源类型稳定编码，如ROLE或MENU，允许后续扩展。 */
	@Column(name = "resource_type", length = 64, nullable = false, comment = "业务资源类型稳定编码，如ROLE或MENU，允许后续扩展")
	private String resourceType;

	/** 资源稳定标识快照，不关联业务外键以保留删除历史。 */
	@Column(name = "resource_id", length = 255, nullable = false, comment = "资源稳定标识快照，不关联业务外键以保留删除历史")
	private String resourceId;

	/** 管理操作的稳定编码。 */
	@Column(name = "operation", length = 64, nullable = false, comment = "管理操作的稳定编码")
	private String operation;

	/** 操作者经过验证的身份签发者。 */
	@Column(name = "actor_issuer", length = 512, nullable = false, comment = "操作者经过验证的身份签发者")
	private String actorIssuer;

	/** 操作者在身份源中的稳定主体标识。 */
	@Column(name = "actor_subject", length = 255, nullable = false, comment = "操作者在身份源中的稳定主体标识")
	private String actorSubject;

	/** 目标身份签发者，非成员操作为空并与目标主体同时为空。 */
	@Column(name = "target_issuer", length = 512, comment = "目标身份签发者，非成员操作为空并与目标主体同时为空")
	private String targetIssuer;

	/** 目标稳定主体，非成员操作为空并与目标签发者同时为空。 */
	@Column(name = "target_subject", length = 255, comment = "目标稳定主体，非成员操作为空并与目标签发者同时为空")
	private String targetSubject;

	/** 经过筛选的操作摘要，不包含凭据或完整请求。 */
	@Column(name = "summary", length = 512, nullable = false, comment = "经过筛选的操作摘要，不包含凭据或完整请求")
	private String summary;

	/** 操作后的资源版本，删除时记录删除前版本，未提供时为空。 */
	@Column(name = "resource_version", comment = "操作后的资源版本，删除时记录删除前版本，未提供时为空")
	private Long resourceVersion;

	/** 变更前白名单快照，未采集时为空，根对象且UTF8序列化最多131072字节。 */
	@JdbcTypeCode(SqlTypes.JSON)
	@Column(name = "previous_state", comment = "变更前白名单快照，未采集时为空，根对象且UTF8序列化最多131072字节")
	private String previousState;

	/** 变更后白名单快照，删除时为空，根对象且UTF8序列化最多131072字节。 */
	@JdbcTypeCode(SqlTypes.JSON)
	@Column(name = "resulting_state", comment = "变更后白名单快照，删除时为空，根对象且UTF8序列化最多131072字节")
	private String resultingState;

	/** 操作发生时间点，与业务变更在同一事务提交。 */
	@Column(name = "occurred_at", nullable = false, comment = "操作发生时间点，与业务变更在同一事务提交")
	private OffsetDateTime occurredAt;

	/** JPA实例化入口，业务使用仓储创建并映射不可变快照。 */
	public SysOperationAudit() {
	}

	/**
	 * @return 业务资源类型稳定编码，如ROLE或MENU，允许后续扩展
	 */
	public String getResourceType() {
		return this.resourceType;
	}

	/**
	 * @param resourceType 业务资源类型稳定编码，如ROLE或MENU，允许后续扩展
	 */
	public void setResourceType(String resourceType) {
		this.resourceType = resourceType;
	}

	/**
	 * @return 资源稳定标识快照，不关联业务外键以保留删除历史
	 */
	public String getResourceId() {
		return this.resourceId;
	}

	/**
	 * @param resourceId 资源稳定标识快照，不关联业务外键以保留删除历史
	 */
	public void setResourceId(String resourceId) {
		this.resourceId = resourceId;
	}

	/**
	 * @return 管理操作的稳定编码
	 */
	public String getOperation() {
		return this.operation;
	}

	/**
	 * @param operation 管理操作的稳定编码
	 */
	public void setOperation(String operation) {
		this.operation = operation;
	}

	/**
	 * @return 操作者经过验证的身份签发者
	 */
	public String getActorIssuer() {
		return this.actorIssuer;
	}

	/**
	 * @param actorIssuer 操作者经过验证的身份签发者
	 */
	public void setActorIssuer(String actorIssuer) {
		this.actorIssuer = actorIssuer;
	}

	/**
	 * @return 操作者在身份源中的稳定主体标识
	 */
	public String getActorSubject() {
		return this.actorSubject;
	}

	/**
	 * @param actorSubject 操作者在身份源中的稳定主体标识
	 */
	public void setActorSubject(String actorSubject) {
		this.actorSubject = actorSubject;
	}

	/**
	 * @return 目标身份签发者，非成员操作为空并与目标主体同时为空
	 */
	public String getTargetIssuer() {
		return this.targetIssuer;
	}

	/**
	 * @param targetIssuer 目标身份签发者，非成员操作为空并与目标主体同时为空
	 */
	public void setTargetIssuer(String targetIssuer) {
		this.targetIssuer = targetIssuer;
	}

	/**
	 * @return 目标稳定主体，非成员操作为空并与目标签发者同时为空
	 */
	public String getTargetSubject() {
		return this.targetSubject;
	}

	/**
	 * @param targetSubject 目标稳定主体，非成员操作为空并与目标签发者同时为空
	 */
	public void setTargetSubject(String targetSubject) {
		this.targetSubject = targetSubject;
	}

	/**
	 * @return 经过筛选的操作摘要，不包含凭据或完整请求
	 */
	public String getSummary() {
		return this.summary;
	}

	/**
	 * @param summary 经过筛选的操作摘要，不包含凭据或完整请求
	 */
	public void setSummary(String summary) {
		this.summary = summary;
	}

	/**
	 * @return 操作后的资源版本，删除时记录删除前版本，未提供时为空
	 */
	public Long getResourceVersion() {
		return this.resourceVersion;
	}

	/**
	 * @param resourceVersion 操作后的资源版本，删除时记录删除前版本，未提供时为空
	 */
	public void setResourceVersion(Long resourceVersion) {
		this.resourceVersion = resourceVersion;
	}

	/**
	 * @return 变更前白名单快照，未采集时为空，根对象且UTF8序列化最多131072字节
	 */
	public String getPreviousState() {
		return this.previousState;
	}

	/**
	 * @param previousState 变更前白名单快照，未采集时为空，根对象且UTF8序列化最多131072字节
	 */
	public void setPreviousState(String previousState) {
		this.previousState = previousState;
	}

	/**
	 * @return 变更后白名单快照，删除时为空，根对象且UTF8序列化最多131072字节
	 */
	public String getResultingState() {
		return this.resultingState;
	}

	/**
	 * @param resultingState 变更后白名单快照，删除时为空，根对象且UTF8序列化最多131072字节
	 */
	public void setResultingState(String resultingState) {
		this.resultingState = resultingState;
	}

	/**
	 * @return 操作发生时间点，与业务变更在同一事务提交
	 */
	public OffsetDateTime getOccurredAt() {
		return this.occurredAt;
	}

	/**
	 * @param occurredAt 操作发生时间点，与业务变更在同一事务提交
	 */
	public void setOccurredAt(OffsetDateTime occurredAt) {
		this.occurredAt = occurredAt;
	}

}
