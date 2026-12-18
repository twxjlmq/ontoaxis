package io.ontoaxis.automation.service.impl;

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.temporal.TemporalAdjusters;
import java.util.OptionalLong;
import java.util.Set;

import io.ontoaxis.automation.dto.AutomationScheduleDTO;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.util.SafeLogger;

/**
 * 按 UTC 纪元分钟计算到期位置。日历计划只认指定时区的本地时刻，夏令时缺口跳过，重叠只取首次。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
final class AutomationSchedule {

	private static final SafeLogger LOG = SafeLogger.getLogger(AutomationSchedule.class);

	private static final Set<String> ZONES = ZoneId.getAvailableZoneIds();

	private AutomationSchedule() {
	}

	/**
	 * @param schedule 规则的时间计划，发布前验证所有字段
	 */
	static void validate(AutomationScheduleDTO schedule) {
		if (schedule == null || schedule.frequency() == null
				|| !Set.of("INTERVAL", "DAILY", "WEEKLY").contains(schedule.frequency()) || schedule.minutes() < 1
				|| schedule.minutes() > 10080 || schedule.weekday() < 1 || schedule.weekday() > 7
				|| schedule.time() == null || !schedule.time().matches("(?:[01][0-9]|2[0-3]):[0-5][0-9]")
				|| schedule.zone() == null || !ZONES.contains(schedule.zone()) || schedule.missed() == null
				|| !Set.of("SKIP", "LATEST").contains(schedule.missed())) {
			LOG.warn("自动化时间计划校验失败");
			throw new BusinessException(422, "AUTOMATION_CONDITION", "请检查周期、时间、时区和错过计划时的处理方式");
		}
		validateThreshold(schedule);
	}

	/**
	 * @param schedule 包含计数阈值的计划
	 */
	private static void validateThreshold(AutomationScheduleDTO schedule) {
		if (schedule.threshold() < 0 || schedule.thresholdOperator() == null
				|| !Set.of("GT", "GTE", "LT", "LTE", "EQ", "NE").contains(schedule.thresholdOperator())) {
			LOG.warn("自动化集合计数条件校验失败");
			throw new BusinessException(422, "AUTOMATION_CONDITION", "请检查集合计数运算符和非负阈值");
		}
	}

	/**
	 * @param schedule 已校验的时间计划
	 * @param cursor 上次扫描结束的纪元分钟，不包含
	 * @param head 本次扫描结束的纪元分钟，包含
	 * @return 至多一个到期位置，跳过策略只接受当前分钟，补跑策略合并为最近一次
	 */
	static OptionalLong due(AutomationScheduleDTO schedule, long cursor, long head) {
		if (cursor >= head)
			return OptionalLong.empty();
		long earliest = "SKIP".equals(schedule.missed()) ? head : cursor + 1;
		long due = "INTERVAL".equals(schedule.frequency()) ? head - head % schedule.minutes()
				: calendarMinute(schedule, head);
		LOG.trace("扫描自动化计划 frequency={} cursor={} head={} due={}", schedule.frequency(), cursor, head, due);
		return due >= earliest ? OptionalLong.of(due) : OptionalLong.empty();
	}

	/**
	 * @param schedule 每天或每周的计划
	 * @param head 当前纪元分钟
	 * @return 最近一次真实存在且已到期的本地时间对应的纪元分钟
	 */
	private static long calendarMinute(AutomationScheduleDTO schedule, long head) {
		var zone = ZoneId.of(schedule.zone());
		var date = Instant.ofEpochSecond(head * 60).atZone(zone).toLocalDate();
		var time = LocalTime.parse(schedule.time());
		boolean weekly = "WEEKLY".equals(schedule.frequency());
		if (weekly)
			date = date.with(TemporalAdjusters.previousOrSame(DayOfWeek.of(schedule.weekday())));
		while (true) {
			var local = date.atTime(time);
			var offsets = zone.getRules().getValidOffsets(local);
			if (!offsets.isEmpty()) {
				long minute = local.toEpochSecond(offsets.getFirst()) / 60;
				if (minute <= head)
					return minute;
			}
			date = date.minusDays(weekly ? 7 : 1);
		}
	}

}
