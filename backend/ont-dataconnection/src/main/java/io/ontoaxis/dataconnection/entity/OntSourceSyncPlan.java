package io.ontoaxis.dataconnection.entity;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Access;
import jakarta.persistence.AccessType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import io.ontoaxis.core.Auditable;
import io.ontoaxis.core.audit.RecordAuditUtils;
import io.ontoaxis.core.dto.RecordAuditDTO;
import io.ontoaxis.core.entity.AbstractRecordEntity;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.dataconnection.dto.SourceSyncPlanDTO;
import io.ontoaxis.dataconnection.dto.SourceSyncRunDTO;

/**
 * 按来源或 GET 接口保存同步间隔，写入下次时间后才发起本次外呼。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Entity
@Table(name = "ont_source_sync_plan", comment = "远程来源的定时同步设置")
@Access(AccessType.FIELD)
public class OntSourceSyncPlan extends AbstractRecordEntity implements Auditable {

	@Column(name = "source_id", length = 50, nullable = false)
	private String sourceId;

	@Column(name = "endpoint_id", length = 50)
	private String endpointId;

	@Column(length = 512, nullable = false)
	private String issuer;

	@Column(length = 255, nullable = false)
	private String subject;

	@Column(name = "source_version", nullable = false)
	private long sourceVersion;

	@Column(name = "endpoint_version", nullable = false)
	private long endpointVersion;

	@Column(name = "interval_minutes", nullable = false)
	private int intervalMinutes;

	@Column(nullable = false)
	private boolean enabled;

	@Column(name = "next_run")
	private Instant nextRun;

	@Column(name = "last_run")
	private Instant lastRun;

	@Column(length = 120, nullable = false)
	private String outcome = "";

	@Version
	private long version;

	/**
	 * 供持久化框架恢复计划。
	 */
	protected OntSourceSyncPlan() {
	}

	/**
	 * 固定计划的所有者及调度对象。
	 * @param actor 已认证的来源负责人
	 * @param sourceId 来源标识
	 * @param endpointId 接口标识，在线文档为空
	 */
	public OntSourceSyncPlan(AuthenticatedIdentity actor, String sourceId, String endpointId) {
		setId(UUID.randomUUID().toString());
		this.sourceId = sourceId;
		this.endpointId = endpointId;
		this.issuer = actor.issuer();
		this.subject = actor.subject();
	}

	/**
	 * 重新保存才接受变化后的输入版本。
	 * @param sourceVersion 来源配置版本
	 * @param endpointVersion 接口配置版本，在线文档为零
	 * @param intervalMinutes 同步间隔分钟数
	 * @param enabled 是否启用定时同步
	 */
	public void configure(long sourceVersion, long endpointVersion, int intervalMinutes, boolean enabled) {
		this.sourceVersion = sourceVersion;
		this.endpointVersion = endpointVersion;
		this.enabled = enabled;
		this.intervalMinutes = intervalMinutes;
		this.nextRun = enabled ? Instant.now().plusSeconds(intervalMinutes * 60L) : null;
		this.outcome = enabled ? "等待下次执行" : "已关闭";
	}

	/**
	 * 固定周期只触发一次，停机期间错过的周期不密集补跑。
	 * @param now 当前领取时间
	 */
	public void advance(Instant now) {
		this.nextRun = now.plusSeconds(intervalMinutes * 60L);
		this.lastRun = now;
		RecordAuditUtils.updated(this, null);
		this.outcome = "已触发";
	}

	/**
	 * 读取已刷新到数据库的版本号。
	 * @return 本轮执行的输入与所有者
	 */
	public SourceSyncRunDTO toSyncRun() {
		return new SourceSyncRunDTO(getId(), issuer, subject, sourceId, sourceVersion, endpointId, endpointVersion,
				version);
	}

	/**
	 * 旧周期不覆盖用户新保存的计划。
	 * @param expected 领取后的计划行版本
	 * @param result 不含正文和凭据的状态摘要
	 * @param pause 是否停止后续周期
	 */
	public void finish(long expected, String result, boolean pause) {
		if (version != expected)
			return;
		RecordAuditUtils.updated(this, null);
		this.outcome = result;
		if (pause) {
			this.enabled = false;
			this.nextRun = null;
		}
	}

	/**
	 * 对外把零预留给未登记计划。
	 * @return 供编辑并发校验的版本
	 */
	public long revision() {
		return version + 1;
	}

	/**
	 * 过期配置不再发起外呼，提示用户确认。
	 * @param available 服务端调度开关
	 * @param currentSource 当前来源版本
	 * @param currentEndpoint 当前接口版本
	 * @return 包含过期提示的计划状态
	 */
	public SourceSyncPlanDTO summary(boolean available, long currentSource, long currentEndpoint) {
		boolean stale = enabled && (sourceVersion != currentSource || endpointVersion != currentEndpoint);
		return new SourceSyncPlanDTO(available, enabled && !stale, intervalMinutes,
				stale || nextRun == null ? "" : nextRun.toString(), lastRun == null ? "" : lastRun.toString(),
				stale ? "配置已变化，请重新确认计划" : outcome, revision(), RecordAuditDTO.from(this));
	}

}
