package io.ontoaxis.access.entity;

import jakarta.persistence.Access;
import jakarta.persistence.AccessType;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import jakarta.persistence.Column;
import io.ontoaxis.core.entity.AbstractRecordCreatorEntity;

/**
 * 只记录个人令牌和机器应用的调用结果摘要。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Entity
@Access(AccessType.FIELD)
@Table(name = "ont_mcp_call", comment = "外部凭据 MCP 调用记录")
public class OntMcpCall extends AbstractRecordCreatorEntity {

	@Column(name = "credential_id", length = 50, nullable = false, comment = "凭据标识")
	private String credentialId;

	@Column(name = "tool", length = 64, nullable = false, comment = "工具名")
	private String tool;

	@Column(name = "status", length = 16, nullable = false, comment = "调用状态")
	private String status;

	@Column(name = "duration_ms", nullable = false, comment = "耗时毫秒")
	private long durationMs;

	/** 供持久化框架加载。 */
	protected OntMcpCall() {
	}

	/**
	 * @param credentialId 已认证的个人或应用凭据
	 * @param tool 工具名
	 * @param status 调用结果
	 * @param durationMs 执行耗时
	 */
	public OntMcpCall(String credentialId, String tool, String status, long durationMs) {
		this.credentialId = credentialId;
		this.tool = tool;
		this.status = status;
		this.durationMs = durationMs;
	}

	/**
	 * @return 工具名
	 */
	public String getTool() {
		return tool;
	}

	/**
	 * @return 调用结果
	 */
	public String getStatus() {
		return status;
	}

	/**
	 * @return 执行耗时
	 */
	public long getDurationMs() {
		return durationMs;
	}

}
