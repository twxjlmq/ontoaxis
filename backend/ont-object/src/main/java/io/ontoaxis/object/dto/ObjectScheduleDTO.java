package io.ontoaxis.object.dto;

import java.time.Instant;

/**
 * 对象定时同步设置。
 *
 * @param version 计划并发版本，首次设置为零
 * @param release 固定的对象类型版本
 * @param intervalMinutes 间隔分钟数，零表示停用
 * @param nextRun 下次执行时间，停用时为空
 * @param lastResult 上次执行结果
 * @author 乌草坡
 * @since 0.1.0
 */
public record ObjectScheduleDTO(long version, long release, int intervalMinutes, Instant nextRun, String lastResult) {
}
