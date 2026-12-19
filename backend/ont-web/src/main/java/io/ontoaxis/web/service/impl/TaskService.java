package io.ontoaxis.web.service.impl;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.pagination.AccessPage;
import io.ontoaxis.core.repository.ResourceLockOperations;
import io.ontoaxis.core.repository.UuidIdentifier;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.web.dto.TaskDTO;
import io.ontoaxis.web.entity.OntTask;
import io.ontoaxis.web.repository.TaskRepository;
import io.ontoaxis.web.service.TaskManagementService;
import io.ontoaxis.web.task.ReadOnlyTaskHandler;
import io.ontoaxis.web.task.TaskLease;
import io.ontoaxis.web.task.TaskState;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 持久任务的短事务边界。处理器在领取提交后执行，外部读取不占用队列锁。 */
@Service
public class TaskService implements TaskManagementService {

	private final Optional<TaskRepository> repository;

	private final ResourceLockOperations locks;

	private final Map<String, ReadOnlyTaskHandler> handlers;

	public TaskService(Optional<TaskRepository> repository, ResourceLockOperations locks,
			List<ReadOnlyTaskHandler> handlers) {
		this.repository = repository;
		this.locks = locks;
		this.handlers = handlers.stream()
			.collect(Collectors.toUnmodifiableMap(ReadOnlyTaskHandler::type, Function.identity()));
	}

	private TaskRepository tasks() {
		return this.repository.orElseThrow(() -> new BusinessException(503, "TASK_UNAVAILABLE", "任务存储不可用"));
	}

	private BusinessException missing() {
		return new BusinessException(404, "TASK_NOT_FOUND", "任务不存在");
	}

	private TaskDTO view(OntTask task, boolean detail) {
		var handler = this.handlers.get(task.getTaskType());
		return task.view(handler == null ? task.getTaskType() : handler.name(), detail);
	}

	@Override
	@Transactional(readOnly = true)
	public AccessPage<TaskDTO> list(AuthenticatedIdentity actor, TaskState state, int page, int size) {
		var rows = tasks().search(actor.issuer(), actor.subject(), state, PageRequest.of(page - 1, size));
		return new AccessPage<>(rows.map(t -> view(t, false)).getContent(), rows.getTotalElements());
	}

	@Override
	@Transactional(readOnly = true)
	public TaskDTO detail(AuthenticatedIdentity actor, String id) {
		TaskRepository repository = tasks();
		String taskId = UuidIdentifier.normalize(id);
		OntTask task = repository.findByIdAndIssuerAndSubject(taskId, actor.issuer(), actor.subject())
			.orElseThrow(this::missing);
		return view(task, true);
	}

	@Override
	@Transactional
	public TaskDTO submit(AuthenticatedIdentity actor, String type, String requestKey) {
		var handler = this.handlers.get(type);
		if (handler == null)
			throw missing();
		var key = UuidIdentifier.normalize(requestKey);
		var repo = tasks();
		this.locks.lockResource("task:queue");
		var existing = repo.findByIssuerAndSubjectAndTaskTypeAndRequestKey(actor.issuer(), actor.subject(), type, key);
		if (existing.isPresent())
			return view(existing.get(), true);
		checkQuota(actor);
		return view(repo.saveAndFlush(new OntTask(actor, type, handler.inputRef(), key)), true);
	}

	private void checkQuota(AuthenticatedIdentity actor) {
		if (tasks().countByIssuerAndSubjectAndFinishedAtIsNull(actor.issuer(), actor.subject()) >= 5
				|| tasks().countByFinishedAtIsNull() >= 200)
			throw new BusinessException(429, "TASK_QUEUE_FULL", "待处理任务过多，请稍后再试");
	}

	@Override
	@Transactional
	public TaskDTO change(AuthenticatedIdentity actor, String id, long version, boolean retry) {
		var repo = tasks();
		if (retry)
			this.locks.lockResource("task:queue");
		var task = repo
			.findForUpdateByIdAndIssuerAndSubject(UuidIdentifier.normalize(id), actor.issuer(), actor.subject())
			.orElseThrow(this::missing);
		if (retry)
			checkQuota(actor);
		task.change(version, retry);
		return view(repo.saveAndFlush(task), true);
	}

	/** 每次只领取一项，使用数据库行锁串行化接管。 */
	@Transactional
	public Optional<TaskLease> claim() {
		if (this.repository.isEmpty())
			return Optional.empty();
		return tasks().claimable(Instant.now())
			.filter(t -> t.claim(Instant.now()))
			.map(t -> new TaskLease(t.getId(), t.getAttempt(), t.getTaskType(), t.getInputRef(), t.owner()));
	}

	/** 在处理器执行之外独立提交进度和终态。 */
	@Transactional
	public boolean checkpoint(TaskLease lease, TaskState state, String label, int progress, String code,
			String result) {
		var task = tasks().findForUpdateById(lease.id()).orElseThrow(this::missing);
		if (!task.checkpoint(lease.fence(), Instant.now()))
			return false;
		if (state == TaskState.RUNNING)
			task.advance(label, progress);
		else
			task.finish(state, label, code, result);
		return true;
	}

	/** 只允许当前处理器支持的输入版本。 */
	public Optional<ReadOnlyTaskHandler> handler(TaskLease lease) {
		return Optional.ofNullable(this.handlers.get(lease.type()))
			.filter(h -> h.inputRef().equals(lease.input()) && !h.stages().isEmpty() && h.stages().size() <= 10);
	}

}
