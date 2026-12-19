package io.ontoaxis.aip.dto;

import java.time.Instant;

/**
 * 单次执行的受控诊断摘要。
 *
 * @param kind 资源类型
 * @param resourceId 资源标识
 * @param name 资源名称
 * @param release 运行发布版本，零为试跑
 * @param requestId 请求标识
 * @param startedAt 开始时间
 * @param status 执行状态
 * @param elapsedMs 耗时毫秒
 * @param errorCode 受控错误码
 * @param calls 本次直接模型请求数
 * @param reported 完整上报用量的请求数
 * @param tokens 已报告输入和输出总量
 * @author 乌草坡
 * @since 0.1.0
 */
public record ObservedRunDTO(String kind, String resourceId, String name, long release, String requestId,
		Instant startedAt, String status, long elapsedMs, String errorCode, long calls, long reported, long tokens) {
}
