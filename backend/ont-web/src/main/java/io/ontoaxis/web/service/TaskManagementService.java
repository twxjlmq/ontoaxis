package io.ontoaxis.web.service;

import io.ontoaxis.core.pagination.AccessPage;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.web.dto.TaskDTO;
import io.ontoaxis.web.task.TaskState;

/** 面向任务拥有模块及管理入口的任务契约，执行租约仅在执行设施内部使用。 */
public interface TaskManagementService {

	/** 在身份范围内分页。 */
	AccessPage<TaskDTO> list(AuthenticatedIdentity actor, TaskState state, int page, int size);

	/** 查询本人任务的过程记录。 */
	TaskDTO detail(AuthenticatedIdentity actor, String id);

	/** 串行检查队列配额及幂等键，重复提交返回原任务。 */
	TaskDTO submit(AuthenticatedIdentity actor, String type, String requestKey);

	/** 按请求携带的版本执行取消或有限重试。 */
	TaskDTO change(AuthenticatedIdentity actor, String id, long version, boolean retry);

}
