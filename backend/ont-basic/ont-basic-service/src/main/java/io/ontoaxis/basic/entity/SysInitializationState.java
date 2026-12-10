package io.ontoaxis.basic.entity;

import io.ontoaxis.core.entity.AbstractCreateTime;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

import java.time.LocalDateTime;

/**
 * 系统初始化状态实体类
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Entity
@jakarta.persistence.Access(jakarta.persistence.AccessType.FIELD)
@Table(name = "sys_initialization_state", comment = "系统初始化状态记录表")
public class SysInitializationState extends AbstractCreateTime {

	/**
	 * 是否已完成首次初始化，完成后不因重启或授权撤销而重置。
	 */
	@Column(name = "initialized", nullable = false, comment = "是否已经初始化")
	private Boolean initialized;

	/**
	 * 初始化流程版本，独立于应用发布版本。
	 */
	@Column(name = "initialization_version", nullable = false, comment = "初始化流程版本，独立于应用发布版本")
	private Integer initializationVersion;

	/**
	 * 首次初始化完成时间，未初始化时为空，与授权及审计同事务提交。
	 */
	@Column(name = "completed_at", comment = "首次初始化完成时间，未初始化时为空，与授权及审计同事务提交")
	private LocalDateTime completedAt;

	/**
	 * JPA实例化入口，业务使用仓储创建并映射不可变快照。
	 */
	public SysInitializationState() {
	}

	/**
	 * @return 是否已完成首次初始化，完成后不因重启或授权撤销而重置
	 */
	public Boolean getInitialized() {
		return this.initialized;
	}

	/**
	 * @param initialized 是否已完成首次初始化，完成后不因重启或授权撤销而重置
	 */
	public void setInitialized(Boolean initialized) {
		this.initialized = initialized;
	}

	/**
	 * @return 初始化流程版本，独立于应用发布版本
	 */
	public Integer getInitializationVersion() {
		return this.initializationVersion;
	}

	/**
	 * @param initializationVersion 初始化流程版本，独立于应用发布版本
	 */
	public void setInitializationVersion(Integer initializationVersion) {
		this.initializationVersion = initializationVersion;
	}

	/**
	 * @return 首次初始化完成时间，未初始化时为空，与授权及审计同事务提交
	 */
	public LocalDateTime getCompletedAt() {
		return this.completedAt;
	}

	/**
	 * @param completedAt 首次初始化完成时间，未初始化时为空，与授权及审计同事务提交
	 */
	public void setCompletedAt(LocalDateTime completedAt) {
		this.completedAt = completedAt;
	}

}
