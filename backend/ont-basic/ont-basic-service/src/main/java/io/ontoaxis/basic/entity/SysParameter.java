package io.ontoaxis.basic.entity;

import jakarta.persistence.Access;
import jakarta.persistence.AccessType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import io.ontoaxis.core.Auditable;
import io.ontoaxis.core.entity.AbstractRecordEntity;

/**
 * 已声明的非敏感系统参数。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Entity
@Access(AccessType.FIELD)
@Table(name = "sys_parameter", comment = "已声明的非敏感系统参数")
public class SysParameter extends AbstractRecordEntity implements Auditable {

	@Column(name = "code", length = 64, nullable = false, updatable = false, comment = "参数声明编码")
	private String code;

	@Column(name = "configured_value", comment = "配置整数值，空值使用声明的默认值")
	private Integer configuredValue;

	@Version
	@Column(name = "version", nullable = false, comment = "参数乐观锁版本")
	private Integer version;

	/**
	 * @return 参数声明编码
	 */
	public String getCode() {
		return this.code;
	}

	/**
	 * @param code 参数声明编码
	 */
	public void setCode(String code) {
		this.code = code;
	}

	/**
	 * @return 配置整数值，空值使用声明的默认值
	 */
	public Integer getConfiguredValue() {
		return this.configuredValue;
	}

	/**
	 * @param configuredValue 配置整数值，空值使用声明的默认值
	 */
	public void setConfiguredValue(Integer configuredValue) {
		this.configuredValue = configuredValue;
	}

	/**
	 * @return 参数乐观锁版本
	 */
	public Integer getVersion() {
		return this.version;
	}

	/**
	 * @param version 参数乐观锁版本
	 */
	public void setVersion(Integer version) {
		this.version = version;
	}

}
