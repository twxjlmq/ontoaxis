package io.ontoaxis.web.task;

import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.web.service.impl.TaskService;
import org.springframework.stereotype.Component;
import io.ontoaxis.core.util.SafeLogger;

/** 单次调度只处理一项只读任务，数据库故障交给过期接管。 */
@Component
public class TaskWorker {

	private static final SafeLogger logger = SafeLogger.getLogger(TaskWorker.class);

	private final TaskService tasks;

	public TaskWorker(TaskService tasks) {
		this.tasks = tasks;
	}

	/** 领取一项任务或立即返回。 */
	public void runNext() {
		this.tasks.claim().ifPresent(this::executeLeasedTask);
	}

	/** 每个阶段之间检查租约和取消。 */
	private void executeLeasedTask(TaskLease lease) {
		var handler = this.tasks.handler(lease).orElse(null);
		if (handler == null) {
			this.tasks.checkpoint(lease, TaskState.FAILED, "任务版本已失效", 0, "INVALID_INPUT", null);
			return;
		}
		var stages = handler.stages();
		String result = null;
		for (int i = 0; i < stages.size(); i++) {
			if (!this.tasks.checkpoint(lease, TaskState.RUNNING, stages.get(i), i * 100 / stages.size(), null, null))
				return;
			try {
				result = handler.execute(lease.owner(), i);
			}
			catch (SecurityException ex) {
				this.tasks.checkpoint(lease, TaskState.FAILED, "当前身份或权限已失效", 0, "ACCESS_DENIED", null);
				return;
			}
			catch (RuntimeException ex) {
				logger.warn("任务执行失败，任务={}，阶段={}，异常类型={}", lease.id(), i, ex);
				boolean unavailable = ex instanceof BusinessException failure && failure.status() == 503;
				this.tasks.checkpoint(lease, TaskState.FAILED, unavailable ? "目录暂不可用" : "阶段执行失败", 0,
						unavailable ? "DIRECTORY_UNAVAILABLE" : "STEP_FAILED", null);
				return;
			}
		}
		this.tasks.checkpoint(lease, TaskState.SUCCEEDED, "执行成功", 100, null, result);
	}

}
