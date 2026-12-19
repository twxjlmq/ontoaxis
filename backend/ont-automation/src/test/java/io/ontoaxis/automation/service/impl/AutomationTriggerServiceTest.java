package io.ontoaxis.automation.service.impl;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import io.ontoaxis.automation.dto.AutomationDefinitionDTO;
import io.ontoaxis.automation.dto.AutomationEventDTO;
import io.ontoaxis.automation.dto.AutomationSummaryDTO;
import io.ontoaxis.automation.dto.AutomationDetailDTO;
import io.ontoaxis.automation.repository.impl.JooqAutomationCatalogRepository;
import io.ontoaxis.automation.dto.AutomationScheduleDTO;
import io.ontoaxis.core.dto.ExecutionParentDTO;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.core.service.DatasetPublicationReader;
import io.ontoaxis.object.dto.ObjectChangeDTO;
import io.ontoaxis.object.dto.ObjectFilterDTO;
import io.ontoaxis.object.service.ObjectEventFeed;
import io.ontoaxis.object.service.ObjectSetReader;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

/**
 * 定时扫描、集合取样、阈值跃迁与试算。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
class AutomationTriggerServiceTest {

	private static final String TYPE_ID = "c48f97a8-5351-460f-9cc1-73b5351492cd";

	private static final AutomationScheduleDTO INTERVAL = new AutomationScheduleDTO("INTERVAL", 30, "09:00", 1,
			"Asia/Shanghai", "LATEST", "GTE", 3);

	private final AuthenticatedIdentity actor = new AuthenticatedIdentity("issuer", "owner", "负责人");

	private final ObjectSetReader sets = mock(ObjectSetReader.class);

	private final AutomationPlanService plan = mock(AutomationPlanService.class);

	private final AutomationEffectService effects = mock(AutomationEffectService.class);

	private final DatasetPublicationReader publications = mock(DatasetPublicationReader.class);

	private final ObjectEventFeed feed = mock(ObjectEventFeed.class);

	private final AutomationTriggerService triggers = new AutomationTriggerService(feed, sets, publications, effects,
			plan, mock(io.ontoaxis.automation.config.AutomationProperties.class),
			mock(io.ontoaxis.automation.security.AutomationExecutionAccess.class));

	/** 入队仅带上游定位及防递归请求，不能将对象值一起写入队列。 */
	@Test
	void objectChangePreservesSource() {
		var rule = new AutomationDefinitionDTO("订单", "", "OBJECT", TYPE_ID, "UPDATE", "EVERY", "", "ALWAYS", "", "", 0,
				Map.of(), false, "", 0, Map.of(), "核对", null, 0, List.of());
		var source = new ExecutionParentDTO("trace", "action");
		var change = new ObjectChangeDTO(7, "order", 2, "UPDATE", Map.of("name", "sensitive"), Map.of(), "request",
				source);
		when(feed.positions(actor, TYPE_ID, "UPDATE", 6, 10, false)).thenReturn(List.of(change));
		assertThat(triggers.events(actor, rule, 6, 7, 10, false))
			.containsExactly(new AutomationEventDTO(7, "order", 2, "UPDATE", Map.of(), Map.of(), "request", source));
	}

	/** 发布从当前检查水位开始，异常重放使用读取时的修订，缺口不跳过。 */
	@Test
	void qualityUsesIndependentPositions() {
		var rule = new AutomationDefinitionDTO("质量告警", "", "DATASET", TYPE_ID, "QUALITY", "EVERY", "", "ALWAYS", "", "",
				0, Map.of(), false, "", 0, Map.of(), "核对报告", null, 0, List.of());
		when(publications.qualityHead(actor, TYPE_ID)).thenReturn(7L);
		assertThat(triggers.activate(actor, rule)).isEqualTo(7);
		assertThat(triggers.events(actor, rule, 0, 0, 1, true)).isEmpty();
		var issue = new io.ontoaxis.core.dto.DatasetQualityEventDTO(8, "run", 3, "WARNING", 50);
		when(publications.qualityEvents(actor, TYPE_ID, 7, 9, 1)).thenReturn(List.of(issue));
		var events = triggers.events(actor, rule, 7, 9, 1, false);
		assertThat(events).containsExactly(new AutomationEventDTO(8, "run", 3, "QUALITY", Map.of(), Map.of(), null));
		when(publications.qualityEvent(actor, TYPE_ID, 8)).thenReturn(issue);
		assertThat(triggers.snapshot(actor, rule, 8)).isEqualTo(events.getFirst());
		assertThatThrownBy(() -> triggers.events(actor, rule, 7, 9, 2, false)).isInstanceOf(BusinessException.class);
	}

	/** 同一数据集更换事件类型时，旧订阅只能消费到旧事件流的独立水位。 */
	@ParameterizedTest
	@CsvSource({ "PUBLISH,QUALITY,8,2", "QUALITY,PUBLISH,2,8" })
	void changingDatasetFeedDrainsOnlyOldStream(String previous, String next, long before, long after) {
		var catalog = mock(JooqAutomationCatalogRepository.class);
		var queue = mock(AutomationQueueService.class);
		var service = new AutomationCatalogService(catalog, triggers, queue);
		var summary = new AutomationSummaryDTO("id", "数据", "", "", 3, 1, true, true, null);
		var draft = new AutomationDetailDTO(summary, datasetRule(next));
		var old = new AutomationDetailDTO(summary, datasetRule(previous));
		when(catalog.getDraft(actor, "id", true)).thenReturn(draft);
		when(catalog.getDetail(actor, "id", 1)).thenReturn(old);
		when(catalog.getDetail(actor, "id", 0)).thenReturn(draft);
		when(publications.qualityHead(actor, TYPE_ID)).thenReturn(2L);
		when(publications.latest(actor, TYPE_ID)).thenReturn(8L);
		service.publish(actor, "id", 3);
		verify(queue).beforeSwitch(actor, "id", 1, old.definition(), before);
		verify(catalog).publish(actor, "id", 3, after);
	}

	/**
	 * @return 同一清单的事件条件
	 */
	private AutomationDefinitionDTO datasetRule(String event) {
		return new AutomationDefinitionDTO("数据", "", "DATASET", TYPE_ID, event, "EVERY", "", "ALWAYS", "", "", 0,
				Map.of(), false, "", 0, Map.of(), "核对报告", null, 0, List.of());
	}

	/** 合并停机期间错过的多个间隔，重复扫描同一时间点不会再次触发。 */
	@Test
	void coalescesMissedIntervalsAndKeepsScheduledTime() {
		var rule = rule("TIME", "EVERY", INTERVAL);
		long before = Instant.now().getEpochSecond() / 60;
		assertThat(triggers.activate(actor, rule)).isBetween(before, Instant.now().getEpochSecond() / 60);
		var events = triggers.events(actor, rule, 75, 186, 20, false);
		assertThat(events).hasSize(1);
		var event = events.getFirst();
		assertThat(event.position()).isEqualTo(180);
		assertThat(event.version()).isEqualTo(180);
		assertThat(event.id()).isEqualTo(UUID.fromString(event.id()).toString());
		assertThat(triggers.events(actor, rule, 180, 186, 20, false)).isEmpty();
		assertThat(triggers.events(actor, rule, 187, 186, 20, false)).isEmpty();
		var snapshot = triggers.snapshot(actor, rule, event.position());
		assertThat(snapshot.id()).isEqualTo(event.id());
		assertThat(snapshot.fields()).containsExactlyEntriesOf(Map.of("time", "1970-01-01T03:00:00Z"));
		verifyNoInteractions(sets);
	}

	/** 仅当前分钟到期时才接受跳过策略，并按本地日期而非 UTC 日期判断星期。 */
	@Test
	void skipsMissedLocalMonday() {
		var schedule = new AutomationScheduleDTO("WEEKLY", 60, "00:30", 1, "Asia/Shanghai", "SKIP", "GTE", 1);
		long monday = minute("2026-12-20T16:30:00Z");
		assertThat(AutomationSchedule.due(schedule, monday - 1440, monday)).hasValue(monday);
		assertThat(AutomationSchedule.due(schedule, monday - 1440, monday + 1)).isEmpty();
		assertThat(AutomationSchedule.due(schedule, monday - 1440, monday + 1440)).isEmpty();
	}

	/** 纽约三月的 02:30 不存在，十一月两次 01:30 只在首次触发。 */
	@Test
	void handlesDaylightSavingGapAndOverlap() {
		var spring = new AutomationScheduleDTO("DAILY", 60, "02:30", 1, "America/New_York", "LATEST", "GTE", 1);
		long prior = minute("2026-03-07T07:30:00Z");
		long gap = minute("2026-03-08T07:30:00Z");
		assertThat(AutomationSchedule.due(spring, prior, gap)).isEmpty();
		assertThat(AutomationSchedule.due(spring, prior - 1, gap)).hasValue(prior);
		var autumn = new AutomationScheduleDTO("DAILY", 60, "01:30", 1, "America/New_York", "LATEST", "GTE", 1);
		long first = minute("2026-11-01T05:30:00Z");
		assertThat(AutomationSchedule.due(autumn, first - 1, first)).hasValue(first);
		assertThat(AutomationSchedule.due(autumn, first, first + 60)).isEmpty();
	}

	/** 无效时区和越界时刻不能保存为可执行计划。 */
	@ParameterizedTest
	@CsvSource({ "Mars/Test,09:00,1,60", "Asia/Shanghai,24:00,1,60", "UTC,09:00,8,60", "UTC,09:00,1,0" })
	void rejectsInvalidSchedule(String zone, String time, int day, int minutes) {
		var schedule = new AutomationScheduleDTO("DAILY", minutes, time, day, zone, "LATEST", "GT", 0);
		assertThatThrownBy(() -> triggers.activate(actor, rule("TIME", "EVERY", schedule)))
			.isInstanceOf(BusinessException.class);
		verifyNoInteractions(plan);
	}

	/** 入队时仅记录位置，到执行阶段才读取允许访问的集合计数。 */
	@Test
	void samplesOnlyWhenTakingSnapshotAndDetectsThresholdCrossings() {
		var rule = rule("OBJECT_SET", "ENTER", INTERVAL);
		var filters = List.of(new ObjectFilterDTO("price", "GTE", "80"));
		triggers.activate(actor, rule);
		verify(sets).validateFilters(actor, TYPE_ID, filters);
		verify(plan).validate(actor, rule, Set.of());
		var queued = triggers.events(actor, rule, 75, 90, 1, false).getFirst();
		assertThat(queued.id()).isEqualTo(TYPE_ID);
		assertThat(queued.fields()).isEmpty();
		verifyNoMoreInteractions(sets);
		when(sets.count(actor, TYPE_ID, filters)).thenReturn(3L);
		var sample = triggers.snapshot(actor, rule, queued.position());
		assertThat(sample.fields())
			.containsExactlyInAnyOrderEntriesOf(Map.of("count", "3", "time", "1970-01-01T01:30:00Z"));
		assertThat(triggers.matches(rule, sample)).isTrue();
		assertThat(triggers.matches(rule, previous(sample, "4"))).isFalse();
		assertThat(triggers.matches(rule, previous(sample, "2"))).isTrue();
		assertThat(triggers.matches(rule("OBJECT_SET", "EVERY", INTERVAL), previous(sample, "4"))).isTrue();
	}

	/** 审批恢复时复核访问范围，保留首次取样的零值且不再次扫描实例。 */
	@Test
	void rechecksAccessWithoutResamplingOnResume() {
		var rule = rule("OBJECT_SET", "ENTER", INTERVAL);
		var resumed = triggers.snapshot(actor, rule, 90, 0L);
		assertThat(resumed.fields()).containsEntry("count", "0");
		verify(sets).validateFilters(actor, TYPE_ID, List.of(new ObjectFilterDTO("price", "GTE", "80")));
		verifyNoMoreInteractions(sets);
	}

	/** 受限对象的取样数量必须仍能在当前行范围内得出。 */
	@Test
	void rechecksRestrictedCountBeforeReusingSample() {
		var rule = rule("OBJECT_SET", "ENTER", INTERVAL);
		when(feed.restrictedHistory(actor, TYPE_ID)).thenReturn(true);
		when(sets.count(actor, TYPE_ID, rule.setFilters())).thenReturn(2L, 1L);
		assertThat(triggers.snapshot(actor, rule, 90, 2L).fields()).containsEntry("count", "2");
		assertThatThrownBy(() -> triggers.snapshot(actor, rule, 90, 2L)).isInstanceOfSatisfying(BusinessException.class,
				error -> assertThat(error.code()).isEqualTo("AUTOMATION_COUNT_CHANGED"));
	}

	/** 未满足阈值时试算不会继续执行函数、动作等后续步骤。 */
	@Test
	void previewsCurrentCountWithoutExecutingEffects() {
		var rule = rule("OBJECT_SET", "EVERY", INTERVAL);
		assertThat(triggers.preview(actor, rule).matched()).isFalse();
		verify(sets).count(actor, TYPE_ID, List.of(new ObjectFilterDTO("price", "GTE", "80")));
		verify(plan).validate(actor, rule, Set.of());
		verifyNoMoreInteractions(plan);
	}

	/** 授权通过后才可锁定已保存集合，试算只读且不会再次加锁。 */
	@Test
	void reservesOnlyAfterAuthorizationAndOnlyForPublication() {
		String id = UUID.randomUUID().toString();
		var schedule = new AutomationScheduleDTO("INTERVAL", 10, "09:00", 1, "UTC", "LATEST", "GTE", 1, "COUNT", id,
				2L);
		var rule = new AutomationDefinitionDTO("提醒", "", "OBJECT_SET", TYPE_ID, "OBJECT_SET", "EVERY", "", "ALWAYS", "",
				"", 0, Map.of(), false, "", 0, Map.of(), "检查价格", schedule, 0, List.of());
		triggers.activate(actor, rule);
		var order = inOrder(effects);
		order.verify(effects).authorize(actor, rule);
		order.verify(effects).reserve(actor, id);
		order.verify(effects).scope(actor, rule);
		triggers.preview(actor, rule);
		verify(effects).reserve(actor, id);
	}

	/** 版本变化不会导致同一标识反复进入，退出只保留上一次命中的版本。 */
	@Test
	void comparesIdentityAndKeepsExitVersion() {
		var prior = Map.of("same", 1L, "gone", 5L);
		var current = Map.of("same", 2L, "new", 7L);
		assertThat(AutomationQueueService.difference(prior, current, false))
			.containsExactlyEntriesOf(Map.of("new", 7L));
		assertThat(AutomationQueueService.difference(prior, current, true))
			.containsExactlyEntriesOf(Map.of("gone", 5L));
		assertThat(AutomationQueueService.difference(current, current, true)).isEmpty();
		assertThat(AutomationQueueService.difference(current, Map.of(), true))
			.containsExactlyInAnyOrderEntriesOf(current);
	}

	/** 逐对象计划不能同时判定计数门槛，普通定时触发不能伪装成集合。 */
	@Test
	void rejectsInvalidMemberModes() {
		var schedule = new AutomationScheduleDTO("INTERVAL", 10, "09:00", 1, "UTC", "LATEST", "GTE", 0, "ENTER", "",
				0L);
		var member = rule("OBJECT_SET", "EVERY", schedule);
		assertThat(member.perMember()).isTrue();
		var event = new AutomationEventDTO(10, "member", 3, "SET_ENTER", Map.of(), Map.of(), null);
		assertThat(triggers.matches(member, event)).isTrue();
		assertThatThrownBy(() -> triggers.activate(actor, rule("TIME", "EVERY", schedule)))
			.isInstanceOf(BusinessException.class);
		assertThatThrownBy(() -> triggers.activate(actor, rule("OBJECT_SET", "ENTER", schedule)))
			.isInstanceOf(BusinessException.class);
		verifyNoInteractions(plan);
	}

	/**
	 * @return 指定 UTC 时刻的纪元分钟
	 */
	private long minute(String iso) {
		return Instant.parse(iso).getEpochSecond() / 60;
	}

	/**
	 * @return 使用同一当前计数和指定前值的样本
	 */
	private AutomationEventDTO previous(AutomationEventDTO event, String count) {
		return new AutomationEventDTO(event.position(), event.id(), event.version(), event.kind(), event.fields(),
				Map.of("count", count), null);
	}

	/**
	 * @return 纯时间或按价格筛选的集合规则
	 */
	private AutomationDefinitionDTO rule(String trigger, String mode, AutomationScheduleDTO schedule) {
		boolean set = "OBJECT_SET".equals(trigger);
		return new AutomationDefinitionDTO("提醒", "", trigger, set ? TYPE_ID : "", trigger, mode, set ? "price" : "",
				set ? "GTE" : "ALWAYS", set ? "80" : "", "", 0, Map.of(), false, "", 0, Map.of(), "检查价格", schedule, 0,
				List.of());
	}

}
