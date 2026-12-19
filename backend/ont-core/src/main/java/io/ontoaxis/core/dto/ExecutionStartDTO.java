package io.ontoaxis.core.dto;

import io.ontoaxis.core.security.identity.AuthenticatedIdentity;

/**
 * 只有执行定位和资源标识，不复制参数、回答或异常正文。
 *
 * @param actor 当前执行人
 * @param kind 调用类型
 * @param resourceId 资源编号，模型沿用直接调用者的资源编号
 * @param release 发布版本
 * @param requestId 业务执行编号
 * @param model 模型名称
 * @param parent 可信上游
 * @author 乌草坡
 * @since 0.1.0
 */
public record ExecutionStartDTO(AuthenticatedIdentity actor, String kind, String resourceId, long release,
		String requestId, String model, ExecutionParentDTO parent) {
}
