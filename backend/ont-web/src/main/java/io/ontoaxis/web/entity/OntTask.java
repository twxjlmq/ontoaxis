package io.ontoaxis.web.entity;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Access;
import jakarta.persistence.AccessType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import io.ontoaxis.core.audit.RecordAuditUtils;
import io.ontoaxis.core.dto.RecordAuditDTO;
import io.ontoaxis.core.entity.AbstractRecordCreatorEntity;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.web.dto.TaskDTO;
import io.ontoaxis.web.task.TaskState;

/**
 * 只读任务的状态机，每次领取递增 attempt，旧执行者不能覆盖新结果。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Entity
@Table(name = "ont_task", comment = "后台任务")
@Access(AccessType.FIELD)
public class OntTask extends AbstractRecordCreatorEntity {

	private static final int MAX_ATTEMPTS = 3;

	@Column(name = "issuer", length = 512, comment = "签发者")
	private String issuer;

	@Column(name = "subject", length = 255, comment = "发起兼执行主体")
	private String subject;

	@Column(name = "owner_name", length = 255, comment = "发起人")
	private String ownerName;

	@Column(name = "task_type", length = 80, comment = "任务类型")
	private String taskType;

	@Column(name = "input_ref", length = 128, comment = "版本化输入")
	private String inputRef;

	@Column(name = "request_key", length = 50, comment = "幂等键")
	private String requestKey;

	@Enumerated(EnumType.STRING)
	@Column(name = "state", length = 32, comment = "状态")
	private TaskState state;

	@Column(name = "stage", length = 80, comment = "阶段")
	private String stage;

	@Column(name = "progress", comment = "进度百分比")
	private int progress;

	@Column(name = "attempt", comment = "领取次数")
	private int attempt;

	@Version
	@Column(name = "version", comment = "版本")
	private long version;

	@Column(name = "created_at", comment = "创建时间")
	private Instant createdAt;

	@Column(name = "updated_at", comment = "更新时间")
	private Instant updatedAt;

	@Column(name = "started_at", comment = "当前尝试开始时间")
	private Instant startedAt;

	@Column(name = "finished_at", comment = "结束时间")
	private Instant finishedAt;

	@Column(name = "lease_until", comment = "租约截止时间")
	private Instant leaseUntil;

	@Column(name = "error_code", length = 64, comment = "错误码")
	private String errorCode;

	@Column(name = "result_ref", length = 128, comment = "结果摘要")
	private String resultRef;

	@Column(name = "history", columnDefinition = "text", comment = "运行记录")
	private String history;

	protected OntTask() {
	}

	/** 在当前用户和任务类型下按请求键去重。 */
	public OntTask(AuthenticatedIdentity actor, String type, String input, String key) {
		setId(UUID.randomUUID().toString());
		RecordAuditUtils.created(this, actor);
		this.issuer = actor.issuer();
		this.subject = actor.subject();
		this.ownerName = actor.recordName() == null ? actor.subject() : actor.recordName();
		this.taskType = type;
		this.inputRef = input;
		this.requestKey = key;
		this.createdAt = Instant.now();
		this.history = "";
		queue();
	}

	private void queue() {
		this.startedAt = null;
		this.finishedAt = null;
		this.errorCode = null;
		this.progress = 0;
		record(TaskState.QUEUED, "等待执行");
	}

	private void record(TaskState next, String message) {
		this.state = next;
		this.stage = message;
		this.updatedAt = Instant.now();
		this.history += this.updatedAt + "  " + message + "\n";
	}

	private boolean cancellable() {
		return this.state == TaskState.QUEUED || this.state == TaskState.RUNNING;
	}

	private boolean retryable() {
		return this.attempt < MAX_ATTEMPTS && (this.state == TaskState.TIMED_OUT
				|| this.state == TaskState.FAILED && "DIRECTORY_UNAVAILABLE".equals(this.errorCode));
	}

	/** 对活动任务请求协作取消，对已结束任务按错误类型决定是否重新入队。 */
	public void change(long expected, boolean retry) {
		if (this.version != expected || !(retry ? retryable() : cancellable()))
			throw new BusinessException(409, "TASK_CONFLICT", "任务状态已变化或不支持此操作，请刷新");
		if (retry)
			queue();
		else if (this.state == TaskState.QUEUED)
			finish(TaskState.CANCELLED, "已终止", null, null);
		else
			record(TaskState.CANCEL_REQUESTED, "等待当前阶段停止");
	}

	/** 过期只读任务允许重新领取，超过次数或失联后无法确认停止则记录未知。 */
	public boolean claim(Instant now) {
		if (this.finishedAt != null || this.leaseUntil != null && this.leaseUntil.isAfter(now))
			return false;
		if (this.attempt >= MAX_ATTEMPTS || this.state == TaskState.CANCEL_REQUESTED) {
			finish(TaskState.UNKNOWN, "执行记录中断，需人工核实", "LEASE_LOST", null);
			return false;
		}
		if (this.state == TaskState.RUNNING)
			record(TaskState.RUNNING, "租约过期，重新接管");
		this.attempt++;
		this.startedAt = now;
		this.progress = 0;
		this.leaseUntil = now.plusSeconds(60);
		record(TaskState.RUNNING, "第 " + this.attempt + " 次执行");
		return true;
	}

	/** 阶段前后均校验执行批次和租约，终止请求只在处理器已退出读取时确认。 */
	public boolean checkpoint(int fence, Instant now) {
		if (this.attempt != fence || this.leaseUntil == null || !this.leaseUntil.isAfter(now))
			return false;
		if (this.state == TaskState.CANCEL_REQUESTED) {
			finish(TaskState.CANCELLED, "已终止", null, null);
			return false;
		}
		if (this.startedAt.plusSeconds(45).isBefore(now)) {
			finish(TaskState.TIMED_OUT, "执行超时", "TIMEOUT", null);
			return false;
		}
		return this.state == TaskState.RUNNING;
	}

	/** 更新当前阶段，最多十个阶段。 */
	public void advance(String label, int percent) {
		this.progress = percent;
		record(TaskState.RUNNING, label);
	}

	/** 写入终态并释放租约。 */
	public void finish(TaskState next, String message, String code, String result) {
		this.leaseUntil = null;
		this.errorCode = code;
		this.resultRef = result;
		if (next == TaskState.SUCCEEDED)
			this.progress = 100;
		record(next, message);
		this.finishedAt = this.updatedAt;
	}

	/**
	 * @return 经服务端裁剪的展示摘要
	 */
	public TaskDTO view(String name, boolean detail) {
		return new TaskDTO(getId(), name, this.state, this.stage, this.progress, this.attempt, this.version,
				this.createdAt, this.startedAt, this.finishedAt, this.updatedAt, this.errorCode, this.resultRef,
				detail ? this.history : null, cancellable(), retryable(),
				new RecordAuditDTO(getCreatorId(), getCreator(), this.createdAt, null, null, null));
	}

	public String getTaskType() {
		return this.taskType;
	}

	public String getInputRef() {
		return this.inputRef;
	}

	public int getAttempt() {
		return this.attempt;
	}

	public AuthenticatedIdentity owner() {
		return new AuthenticatedIdentity(this.issuer, this.subject, null);
	}

}
