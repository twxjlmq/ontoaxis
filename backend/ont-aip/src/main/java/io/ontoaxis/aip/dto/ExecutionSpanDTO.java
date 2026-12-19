package io.ontoaxis.aip.dto;

import java.time.Instant;

/**
 * 实际调用段，已撤权的父段返回空标识
 *
 * @param id 执行段标识
 * @param parentId 上游执行段标识
 * @param kind 执行类型
 * @param resourceId 资源编号
 * @param name 资源名称
 * @param release 版本
 * @param requestId 业务请求标识
 * @param startedAt 开始时间
 * @param elapsedMs 耗时毫秒
 * @param status 状态
 * @param errorCode 受控错误码
 * @author 乌草坡
 * @since 0.1.0
 */
public record ExecutionSpanDTO(String id, String parentId, String kind, String resourceId, String name, long release,
		String requestId, Instant startedAt, long elapsedMs, String status, String errorCode) {
}
